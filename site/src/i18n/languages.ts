/**
 * The languages of the site. [code] names the folder of a language's page (English is at the root) and its
 * dictionary; [lang] is its BCP 47 tag, for the page's lang and hreflang; [also] are the other primary tags a
 * browser may ask for it by (Norwegian: Bokmål, Nynorsk or plain "no"); [name] is what the language calls itself,
 * in the switcher.
 */
export const languages = [
  { code: 'en', lang: 'en', also: [], name: 'English' },
  { code: 'fr', lang: 'fr', also: [], name: 'Français' },
  { code: 'de', lang: 'de', also: [], name: 'Deutsch' },
  { code: 'sk', lang: 'sk', also: [], name: 'Slovenčina' },
  { code: 'cs', lang: 'cs', also: [], name: 'Čeština' },
  { code: 'sv', lang: 'sv', also: [], name: 'Svenska' },
  { code: 'da', lang: 'da', also: [], name: 'Dansk' },
  { code: 'no', lang: 'nb', also: ['nb', 'nn'], name: 'Norsk' },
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

/** The path of a language's page, under the site's base. */
export function pathOf(code: Code): string {
  const base = import.meta.env.BASE_URL.replace(/\/?$/, '/');
  return code === defaultCode ? base : `${base}${code}/`;
}
