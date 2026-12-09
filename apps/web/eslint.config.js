import js from '@eslint/js'
import configPrettier from 'eslint-config-prettier'
import pluginVue from 'eslint-plugin-vue'
import tseslint from 'typescript-eslint'
import { defineConfig, globalIgnores } from 'eslint/config'
import * as parserVue from 'vue-eslint-parser'

/**
 * apps/web ESLint（flat config）
 *
 * 与 apps/admin/eslint.config.js 同源，差异：
 * - 不接 eslint-plugin-prettier：web 存量代码未按 Prettier 排过版，
 *   接入会重排 50+ 文件（纯换行差异）。这里只用 eslint-config-prettier
 *   关掉格式化类规则，保证只查正确性问题、不改存量排版。
 * - 不接 eslint-plugin-better-tailwindcss（web 的 Tailwind 入口是
 *   src/styles/app.css，且本链路不做类名排序检查）。
 */
export default defineConfig([
  globalIgnores(['**/.*', 'dist/*', '*.d.ts', 'public/*', 'src/assets/**']),
  {
    ...js.configs.recommended,
    rules: {
      'no-debugger': 'off',
      'no-unused-vars': ['error', { argsIgnorePattern: '^_', varsIgnorePattern: '^_' }]
    }
  },
  ...tseslint.configs.recommended.map(config => ({
    ...config,
    files: ['**/*.?([cm])ts', '**/*.?([cm])tsx']
  })),
  {
    files: ['**/*.?([cm])ts', '**/*.?([cm])tsx'],
    rules: {
      '@typescript-eslint/no-redeclare': 'error',
      '@typescript-eslint/ban-ts-comment': 'off',
      '@typescript-eslint/no-explicit-any': 'off',
      '@typescript-eslint/prefer-as-const': 'warn',
      '@typescript-eslint/no-empty-function': 'off',
      '@typescript-eslint/no-non-null-assertion': 'off',
      '@typescript-eslint/no-unused-expressions': 'off',
      '@typescript-eslint/no-unsafe-function-type': 'off',
      '@typescript-eslint/no-import-type-side-effects': 'error',
      '@typescript-eslint/explicit-module-boundary-types': 'off',
      '@typescript-eslint/consistent-type-imports': [
        'error',
        { disallowTypeAnnotations: false, fixStyle: 'inline-type-imports' }
      ],
      '@typescript-eslint/prefer-literal-enum-member': [
        'error',
        { allowBitwiseExpressions: true }
      ],
      '@typescript-eslint/no-unused-vars': [
        'error',
        { argsIgnorePattern: '^_', varsIgnorePattern: '^_' }
      ]
    }
  },
  {
    files: ['**/*.d.ts'],
    rules: {
      'no-restricted-syntax': 'off'
    }
  },
  {
    files: ['**/*.?([cm])js'],
    rules: {
      '@typescript-eslint/no-require-imports': 'off'
    }
  },
  {
    files: ['**/*.vue'],
    languageOptions: {
      parser: parserVue,
      parserOptions: {
        ecmaFeatures: { jsx: true },
        extraFileExtensions: ['.vue'],
        parser: tseslint.parser,
        sourceType: 'module'
      }
    },
    plugins: {
      '@typescript-eslint': tseslint.plugin,
      vue: pluginVue
    },
    processor: pluginVue.processors['.vue'],
    rules: {
      ...pluginVue.configs.base.rules,
      ...pluginVue.configs.essential.rules,
      ...pluginVue.configs.recommended.rules,
      'no-undef': 'off',
      'no-unused-vars': 'off',
      'vue/no-v-html': 'off',
      'vue/require-default-prop': 'off',
      'vue/require-explicit-emits': 'off',
      'vue/multi-word-component-names': 'off',
      'vue/no-setup-props-reactivity-loss': 'off'
    }
  },
  // 必须放最后：关掉与 Prettier 冲突的纯格式化规则（只关风格，不动正确性规则）
  { rules: configPrettier.rules }
])
