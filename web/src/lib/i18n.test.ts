import { describe, expect, it } from "vitest";
import { languages } from "./i18n";
import german from "./locales/de.json";
import spanish from "./locales/es.json";
import french from "./locales/fr.json";
import japanese from "./locales/ja.json";
import korean from "./locales/ko.json";
import portuguese from "./locales/pt-BR.json";
import simplifiedChinese from "./locales/zh-Hans.json";
import traditionalChinese from "./locales/zh-Hant.json";

const catalogs = {
  de: german,
  es: spanish,
  fr: french,
  ja: japanese,
  ko: korean,
  "pt-BR": portuguese,
  "zh-Hans": simplifiedChinese,
  "zh-Hant": traditionalChinese,
} as const;

function placeholders(text: string): string[] {
  return [...text.matchAll(/\{([a-zA-Z][a-zA-Z0-9]*)\}/g)].map(match => match[1]).sort();
}

describe("web localization catalogs", () => {
  it("keeps keys and placeholders aligned across every locale", () => {
    const baseKeys = Object.keys(simplifiedChinese).sort();
    for (const [locale, catalog] of Object.entries(catalogs)) {
      const keys = Object.keys(catalog).sort();
      expect(keys, `${locale} key set`).toEqual(baseKeys);
      for (const [key, value] of Object.entries(catalog)) {
        expect(value.trim().length, `${locale} blank value for ${key}`).toBeGreaterThan(0);
        expect(placeholders(value), `${locale} placeholders for ${key}`).toEqual(placeholders(key));
      }
    }
  });

  it("orders language options with English first, then Latin alphabetical, then CJK", () => {
    expect(Object.keys(languages)).toEqual([
      "en",
      "de",
      "es",
      "fr",
      "pt-BR",
      "zh-Hans",
      "zh-Hant",
      "ja",
      "ko",
    ]);
  });

  it("keeps Traditional Chinese free of Mainland leakage and broken replacements", () => {
    const disallowed = [
      "待應用程式", "服務器", "粘貼", "重復", "硬件", "筆記本", "短信",
      "窗口", "字節", "字符", "登錄", "響應", "啓", "會話", "獲取",
      "撤銷", "搜索", "列表", "打開", "重命名", "當前",
    ];
    const violations: string[] = [];
    for (const [key, value] of Object.entries(traditionalChinese)) {
      for (const term of disallowed) {
        if (value.includes(term)) violations.push(`${key}: '${term}' in ${value}`);
      }
    }
    expect(violations).toEqual([]);
  });
});
