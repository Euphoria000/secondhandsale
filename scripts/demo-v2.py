"""Generate clearly marked fictional inspection attachments for the local product demo. Requires Pillow."""
from pathlib import Path
from datetime import datetime, timedelta
import os
from PIL import Image,ImageDraw,ImageFont
out=Path(__file__).resolve().parent/'demo-credentials'
out.mkdir(exist_ok=True)
fontpath=os.getenv('YX_CJK_FONT','C:/Windows/Fonts/msyh.ttc')
items={1:'星海 S12 · 256GB 雾松绿',3:'云雾灰头戴式降噪耳机',4:'14 英寸轻薄本 · 16GB+512GB',5:'户外运动腕表 · 45mm',7:'墨水屏阅读器 · 32GB',9:'11 英寸平板 · 含手写笔',11:'曜石手机 · 128GB 双卡版',12:'旅行相机 · 定焦 35mm',14:'13 英寸商务本 · 1TB 固态',16:'无线双模键盘 · 静音轴',18:'便携蓝牙音箱 · 复古款',19:'绘图平板 · 256GB'}
for key,goods in items.items():
 im=Image.new('RGB',(1040,690),'#f6faf8');d=ImageDraw.Draw(im)
 def text(x,y,label,n,color='#16483e'):
  d.text((x,y),label,font=ImageFont.truetype(fontpath,n),fill=color)
 d.rounded_rectangle((38,38,1002,652),22,fill='white',outline='#cdded7',width=2)
 text(85,80,'外部质检凭证  /  教学样张',38);text(86,145,'演示资料，不具备实际证明效力',24,'#ae521e')
 d.line((85,210,950,210),fill='#b5cfc3',width=2)
 for idx,(label,val) in enumerate([('关联商品',goods),('出具单位','青杉设备服务中心（虚构）'),('报告编号',f'YX-SAMPLE-{key:03}'),('样张用途','验证上传、审核及商品信息展示')]):
  y=250+idx*72;text(89,y,label,24,'#69817a');text(287,y,val,27)
 d.rounded_rectangle((80,555,955,612),12,fill='#e7f4ef');text(100,567,'仅供毕业设计演示  ·  不含真实机构数据、用户信息或质检结论',23)
 im.save(out/f'{key}.png',optimize=True)
print(len(items),'sample files',out)
