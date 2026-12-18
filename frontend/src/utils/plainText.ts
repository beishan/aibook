export const separators = [
  { label: '回车换行（每行一项）', value: '\r\n' },
  { label: '英文逗号 ,', value: ',' },
  { label: '中文逗号 ，', value: '，' },
  { label: '英文分号 ;', value: ';' },
  { label: '中文分号 ；', value: '；' },
  { label: '顿号 、', value: '、' },
  { label: '空格', value: ' ' },
  { label: '制表符', value: '\t' },
  { label: '自定义', value: 'custom' },
]

export function splitNames(text: string, delimiter: string | null) {
  if (delimiter === '') return []
  // 自动模式保留名称内的空格和分类路径中的斜杠。
  const separator = delimiter === '\r\n' ? /[\r\n]+/ : delimiter ?? /[,，;；、\r\n\t]+/
  return text.split(separator).map(name => name.trim()).filter(Boolean)
}

export async function readTextFile(file: File) {
  if (!/\.txt$/i.test(file.name)) throw new Error('请选择 TXT 文件')
  try {
    const content = new TextDecoder('utf-8', { fatal: true }).decode(await file.arrayBuffer())
    if (content.includes('\0')) throw new Error()
    return content
  } catch {
    throw new Error('无法读取文件，请确认文件为 UTF-8 编码的纯文本')
  }
}
