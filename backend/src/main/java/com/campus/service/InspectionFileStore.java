package com.campus.service;

import com.campus.exception.GlobalException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 凭证不放在 /uploads，读取必须先由商品质检服务核对权限。 */
@Component
public class InspectionFileStore {
    private static final Logger LOG = LoggerFactory.getLogger(InspectionFileStore.class);
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final Pattern STORAGE_KEY = Pattern.compile("[a-f0-9]{32}\\.(jpg|png|pdf)");
    private static final Pattern PDF_END = Pattern.compile("startxref\\s+(\\d{1,8})\\s+%%EOF\\s*\\z");
    private final Path publicRoot;
    private final Path directory;

    public InspectionFileStore(@Value("${file.upload-dir}") String uploads,
                               @Value("${file.inspection-dir:}") String privateDir) {
        publicRoot = Path.of(uploads).toAbsolutePath().normalize();
        directory = privateDir.isBlank() ? publicRoot.resolveSibling("inspection-private")
                : Path.of(privateDir).toAbsolutePath().normalize();
        if (directory.startsWith(publicRoot) || publicRoot.startsWith(directory)) {
            throw new IllegalArgumentException("商品凭证与公开图片必须使用彼此独立的目录");
        }
    }

    public record Document(byte[] bytes, String extension) {
        public String mediaType() {
            return switch (extension) {
                case "jpg" -> "image/jpeg";
                case "png" -> "image/png";
                case "pdf" -> "application/pdf";
                default -> throw new IllegalArgumentException("不支持的附件类型");
            };
        }
    }

    public static Document validate(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_BYTES) {
            throw new GlobalException(400, "请提供不超过 8 MiB 的非空凭证");
        }
        String name = file.getOriginalFilename();
        if (name == null || name.contains("/") || name.contains("\\") || name.contains(":")
                || name.chars().anyMatch(Character::isISOControl) || name.lastIndexOf('.') < 1) {
            throw new GlobalException(400, "文件名无效");
        }
        String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (ext.equals("jpeg")) ext = "jpg";
        if (!ext.equals("jpg") && !ext.equals("png") && !ext.equals("pdf")) throw invalidDocument();
        try (InputStream stream = file.getInputStream()) {
            byte[] bytes = stream.readNBytes(MAX_BYTES + 1);
            Document doc = new Document(bytes, ext);
            if (bytes.length == 0 || bytes.length > MAX_BYTES
                    || !doc.mediaType().equalsIgnoreCase(file.getContentType())) throw invalidDocument();
            if (ext.equals("pdf")) checkPdf(bytes);
            else checkImage(doc);
            return doc;
        } catch (IOException | IllegalArgumentException ex) {
            throw invalidDocument();
        }
    }

    private static GlobalException invalidDocument() {
        return new GlobalException(400, "请上传内容、扩展名与类型一致的 JPEG、PNG 或 PDF 凭证");
    }

    private static void checkImage(Document doc) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(doc.bytes()))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalidDocument();
            ImageReader reader = readers.next();
            try {
                String format = doc.extension().equals("jpg") ? "JPEG" : "PNG";
                if (!reader.getFormatName().equalsIgnoreCase(format)) throw invalidDocument();
                reader.setInput(input, true, true);
                long width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 12000 || height > 12000 || width * height > 24000000) {
                    throw new GlobalException(400, "凭证图片长宽各不能超过 12000 像素，总计不超过 2400 万像素");
                }
                reader.read(0).flush();
            } finally {
                reader.dispose();
            }
        }
    }

    // 只做格式/偏移基本校验，不尝试执行或渲染 PDF。下载接口对 PDF 强制附件响应。
    private static void checkPdf(byte[] bytes) {
        String raw = new String(bytes, StandardCharsets.ISO_8859_1);
        Matcher end = PDF_END.matcher(raw);
        if (!raw.startsWith("%PDF-") || raw.length() < 32 || !raw.substring(5, 8).matches("[12]\\.\\d")
                || !raw.contains(" obj") || !raw.contains("endobj") || !end.find()) throw invalidDocument();
        int offset = Integer.parseInt(end.group(1));
        if (offset < 8 || offset >= end.start()) throw invalidDocument();
        String xref = raw.substring(offset, Math.min(offset + 512, raw.length()));
        if (!xref.startsWith("xref") && !(xref.contains(" obj") && xref.contains("/XRef"))) throw invalidDocument();
    }

    private Path checkedPath(String key) throws IOException {
        if (key == null || !STORAGE_KEY.matcher(key).matches()) throw new IOException("无效凭证标识");
        Path root = directory.toRealPath();
        Path shared = Files.exists(publicRoot) ? publicRoot.toRealPath() : publicRoot;
        if (root.startsWith(shared) || shared.startsWith(root)) throw new IOException("凭证目录配置无效");
        return root.resolve(key);
    }

    /** 与元数据事务绑定；写入失败或事务回滚仅清理本次创建的文件。 */
    String save(Document doc) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) throw new IllegalStateException("凭证保存需要事务");
        String key = UUID.randomUUID().toString().replace("-", "") + "." + doc.extension();
        try {
            Files.createDirectories(directory);
            Path target = checkedPath(key);
            try (var out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) {
                            try {
                                if (checkedPath(key).equals(target)) Files.deleteIfExists(target);
                            } catch (IOException ex) {
                                LOG.warn("清理回滚凭证失败：{}", key, ex);
                            }
                        }
                    }
                });
                out.write(doc.bytes());
            }
            return key;
        } catch (IOException ex) {
            LOG.warn("凭证写入失败", ex);
            throw new GlobalException(500,"凭证保存失败，请稍后重试");
        }
    }

    Document load(String key) {
        try {
            Path target = checkedPath(key);
            if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) throw new IOException("附件不存在");
            try (var stream = Files.newInputStream(target, LinkOption.NOFOLLOW_LINKS)) {
                byte[] bytes = stream.readNBytes(MAX_BYTES + 1);
                if (bytes.length == 0 || bytes.length > MAX_BYTES) throw new IOException("附件大小无效");
                return new Document(bytes, key.substring(key.lastIndexOf('.') + 1));
            }
        } catch (IOException ex) {
            throw new GlobalException(404,"找不到凭证附件");
        }
    }
}
