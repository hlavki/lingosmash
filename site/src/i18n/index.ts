// The texts of every language, checked against the English ones when the site is built.
import en, { type Texts } from './en';
import fr from './fr';
import de from './de';
import sk from './sk';
import cs from './cs';
import sv from './sv';
import da from './da';
import no from './no';
import zh from './zh';
import ja from './ja';
import ko from './ko';
import { defaultCode, languages, type Code } from './languages';

const dictionaries: Record<Code, Texts> = { en, fr, de, sk, cs, sv, da, no, zh, ja, ko };

const placeholders = (text: string) => [...text.matchAll(/\{(\w+)\}/g)].map((m) => m[1]).sort();
const tags = (text: string) => [...text.matchAll(/<\/?([a-z]+)[^>]*>/g)].map((m) => m[0].startsWith('</') ? `/${m[1]}` : m[1]).sort();

/**
 * Throws, naming the text, where [other] differs from the English [source] in more than words: a key or an entry
 * missing or added, an empty text, or a text whose placeholders or inline tags are not the English ones. Astro's
 * build does not check types, so without this a lost text would show as "undefined" and broken markup as broken
 * markup, on a page nobody here reads.
 */
function check(source: unknown, other: unknown, where: string): void {
  if (typeof source === 'string') {
    if (typeof other !== 'string' || other.trim() === '') throw new Error(`${where}: no text`);
    if (placeholders(source).join() !== placeholders(other).join()) throw new Error(`${where}: the placeholders differ from the English`);
    if (tags(source).join() !== tags(other).join()) throw new Error(`${where}: the inline tags differ from the English`);
  } else if (Array.isArray(source)) {
    if (!Array.isArray(other) || other.length !== source.length) throw new Error(`${where}: ${source.length} entries expected`);
    source.forEach((entry, i) => check(entry, other[i], `${where}[${i}]`));
  } else {
    const a = source as Record<string, unknown>;
    const b = (other ?? {}) as Record<string, unknown>;
    const extra = Object.keys(b).filter((key) => !(key in a));
    if (extra.length > 0) throw new Error(`${where}: not in the English texts: ${extra.join(', ')}`);
    for (const key of Object.keys(a)) check(a[key], b[key], `${where}.${key}`);
  }
}

for (const { code } of languages) {
  if (code !== defaultCode) check(en, dictionaries[code], code);
}

export function textsOf(code: Code): Texts {
  return dictionaries[code];
}

/** [text] with each {name} replaced by values[name], markup the page made; a name without a value is an error. */
export function fill(text: string, values: Record<string, string>): string {
  return text.replace(/\{(\w+)\}/g, (_, name: string) => {
    if (!(name in values)) throw new Error(`no value for {${name}} in: ${text}`);
    return values[name];
  });
}
