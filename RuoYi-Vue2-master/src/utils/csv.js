import { saveAs } from 'file-saver'

/**
 * 保存服务端下发的 CSV 文本。
 *
 * 框架注解式 API 的响应体恒为 JSON 信封（无二进制流通道），导出接口因此返回
 * `{ fileName, content, total }`；这里在浏览器端组装 Blob 落盘，并补 UTF-8 BOM，
 * 保证 Excel 打开中文不乱码。
 *
 * @param {{fileName?: string, content?: string}} payload 服务端导出的文本内容
 * @returns {boolean} 无内容可写时返回 false
 */
export function saveCsv(payload) {
  if (!payload || !payload.content) {
    return false
  }
  const blob = new Blob(['\ufeff' + payload.content], { type: 'text/csv;charset=utf-8' })
  saveAs(blob, payload.fileName || 'export.csv')
  return true
}
