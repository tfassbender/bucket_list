import { readdirSync, readFileSync, statSync } from 'node:fs'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'
import { LIST_COLORS, LIST_ICONS } from '../lib/listStyle'
import de from './de.json'
import en from './en.json'

type Messages = { [key: string]: string | Messages }

function flatten(messages: Messages, prefix = ''): string[] {
  return Object.entries(messages).flatMap(([key, value]) =>
    typeof value === 'string' ? [`${prefix}${key}`] : flatten(value, `${prefix}${key}.`))
}

const deKeys = new Set(flatten(de))
const enKeys = new Set(flatten(en))
const PLURAL_SUFFIXES = ['', '_one', '_other']
const exists = (key: string) => PLURAL_SUFFIXES.some((suffix) => deKeys.has(key + suffix))

function sourceFiles(dir: string): string[] {
  return readdirSync(dir).flatMap((name) => {
    const path = join(dir, name)
    if (statSync(path).isDirectory()) return sourceFiles(path)
    return /\.tsx?$/.test(name) && !name.includes('.test.') ? [path] : []
  })
}

/** String literals that look like translation keys of one of our namespaces, e.g. 'list.fields.title'. */
function usedKeys(): string[] {
  const namespaces = Object.keys(de).join('|')
  const pattern = new RegExp(`['"\`]((?:${namespaces})\\.[A-Za-z0-9_.-]+)['"\`]`, 'g')
  const srcDir = join(__dirname, '..')
  return [...new Set(sourceFiles(srcDir).flatMap((file) =>
    [...readFileSync(file, 'utf8').matchAll(pattern)].map((match) => match[1])))]
}

describe('translations', () => {
  it('have the same keys in German and English', () => {
    expect([...enKeys].filter((key) => !deKeys.has(key))).toEqual([])
    expect([...deKeys].filter((key) => !enKeys.has(key))).toEqual([])
  })

  it('contain every key used in the source code', () => {
    expect(usedKeys().filter((key) => !exists(key))).toEqual([])
  })

  it('name every list icon and color', () => {
    const missing = [...LIST_ICONS.map((icon) => `list.icons.${icon}`), ...LIST_COLORS.map((color) => `list.colors.${color}`)]
      .filter((key) => !exists(key))
    expect(missing).toEqual([])
  })

  it('translate every error code of the API contract', () => {
    const contract = readFileSync(join(__dirname, '../../../doc/api.md'), 'utf8')
    const codes = new Set([...contract.matchAll(/`([A-Z][A-Z_]+)`/g)].map((match) => match[1]))
    codes.delete('OWNER')
    codes.delete('MEMBER')
    expect([...codes].filter((code) => !exists(`error.${code}`))).toEqual([])
  })
})
