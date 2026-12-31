import { createLogger, defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

const baseLogger = createLogger()
const customLogger = {
  ...baseLogger,
  info(msg, options) {
    if (typeof msg === 'string') {
      msg = msg.replace(/\n\s*➜\s*Local:\s*[^\n]+\n?/g, '\n')
    }
    baseLogger.info(msg, options)
  }
}

export default defineConfig({
  customLogger,
  cacheDir: process.env.VITE_API_BASE_URL?.endsWith(':8082') ? 'node_modules/.vite-qa' : 'node_modules/.vite',
  // Avoid re-optimizing dependencies while navigating between user and admin routes.
  optimizeDeps: {
    include: [
      'element-plus/es', 'element-plus/es/components/radio-button/style/css',
      'echarts/core', 'echarts/charts', 'echarts/components', 'echarts/renderers',
      ...('base aside badge breadcrumb breadcrumb-item button card col config-provider container descriptions descriptions-item dialog dropdown dropdown-item dropdown-menu empty form form-item header icon input input-number loading main menu menu-item message message-box option pagination popover radio radio-group row scrollbar select table table-column tag upload')
        .split(' ').map(name => `element-plus/es/components/${name}/style/css`),
    ],
  },
  plugins: [
    vue(),
    AutoImport({
      resolvers: [ElementPlusResolver()],
    }),
    Components({
      resolvers: [ElementPlusResolver()],
    }),
    {
      name: 'show-entry-urls',
      configureServer(server) {
        const print = () => {
          const local = server.resolvedUrls?.local?.[0]
          const network = server.resolvedUrls?.network?.[0]
          const base = local || network
          if (!base) return
          const userUrl = base
          const adminUrl = new URL('/admin/login', base).toString()
          console.log(`  ➜  User:   ${userUrl}`)
          console.log(`  ➜  Admin:  ${adminUrl}`)
        }
        server.httpServer?.once('listening', () => {
          setTimeout(print, 0)
        })
      }
    }
  ],
})
