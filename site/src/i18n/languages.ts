/**
 * The languages of the site. [code] names the folder of a language's page (English is at the root) and its
 * dictionary; [lang] is its BCP 47 tag, for the page's lang and hreflang; [also] are the other tags a browser may
 * ask for it by, in lower case (Norwegian: Bokmål, Nynorsk or plain "no"); [name] is what the language calls
 * itself, in the switcher. Traditional Chinese is asked of English: its readers are not given the other script, as
 * in the window (InterfaceLanguage.of).
 */
export const languages = [
  { code: 'en', lang: 'en', also: ['zh-hant', 'zh-tw', 'zh-hk', 'zh-mo'], name: 'English' },
  { code: 'fr', lang: 'fr', also: [], name: 'Français' },
  { code: 'de', lang: 'de', also: [], name: 'Deutsch' },
  { code: 'sk', lang: 'sk', also: [], name: 'Slovenčina' },
  { code: 'cs', lang: 'cs', also: [], name: 'Čeština' },
  { code: 'sv', lang: 'sv', also: [], name: 'Svenska' },
  { code: 'da', lang: 'da', also: [], name: 'Dansk' },
  { code: 'no', lang: 'nb', also: ['nb', 'nn'], name: 'Norsk' },
  { code: 'zh', lang: 'zh-Hans', also: [], name: '简体中文' },
  { code: 'ja', lang: 'ja', also: [], name: '日本語' },
  { code: 'ko', lang: 'ko', also: [], name: '한국어' },
] as const;

export type Code = (typeof languages)[number]['code'];
export type Language = (typeof languages)[number];

/** The language of the root page, and the one for search engines that ask for none (x-default). */
export const defaultCode: Code = 'en';

export function language(code: Code): Language {
  const found = languages.find((it) => it.code === code);
  if (!found) throw new Error(`no such language: ${code}`);
  return found;
}

/** The pages every language has: the home page, and the others by the folder they are in. */
export type Page = 'home' | 'enterprise';

/** The path of a [page] in a language, under the site's base. */
export function pathOf(code: Code, page: Page = 'home'): string {
  const base = import.meta.env.BASE_URL.replace(/\/?$/, '/');
  const home = code === defaultCode ? base : `${base}${code}/`;
  return page === 'home' ? home : `${home}${page}/`;
}
