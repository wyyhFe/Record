// @ts-check
/**
 * 提交规范：gitmoji + Conventional Commits
 * 与 .releaserc.json 的 semantic-release-gitmoji 规则联动：
 *   💥 :boom: → major    ✨ :sparkles: → minor    🐛/♻️/💄/… → patch
 *   docs/chore/ci(:memo:/:hammer:/:construction_worker:) → 不发版
 */
export default {
  extends: ['gitmoji'],
  rules: {
    'header-max-length': [2, 'always', 108],
    'subject-empty': [2, 'never'],
    'type-empty': [2, 'never'],
    'body-leading-blank': [2, 'always'],
    'footer-leading-blank': [1, 'always']
  }
};
