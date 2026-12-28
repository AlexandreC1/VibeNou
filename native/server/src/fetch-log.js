import { backups } from './backup.js'
import { backupSettings } from './settings.js'

const [name, path] = process.argv.slice(2)
for (let tries = 5; ; tries--) {
  try {
    await backups(backupSettings()).log(name, path)
    break
  } catch (error) {
    if (error.status === 404) process.exit(1)
    if (!tries) process.exit(200)
    await new Promise((go) => setTimeout(go, 2000))
  }
}
