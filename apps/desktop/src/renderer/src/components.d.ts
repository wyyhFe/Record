/* 全局组件类型声明：Element Plus 全局组件 + 保留的业务组件 */

declare module 'vue' {
  export interface GlobalComponents {
    ElButton: typeof import('element-plus')['ElButton']
    ElInput: typeof import('element-plus')['ElInput']
    ElSelect: typeof import('element-plus')['ElSelect']
    ElOption: typeof import('element-plus')['ElOption']
    ElTag: typeof import('element-plus')['ElTag']
    ElDialog: typeof import('element-plus')['ElDialog']
    ElTable: typeof import('element-plus')['ElTable']
    ElTableColumn: typeof import('element-plus')['ElTableColumn']
    ElSwitch: typeof import('element-plus')['ElSwitch']
    ElSegmented: typeof import('element-plus')['ElSegmented']
    ElDatePicker: typeof import('element-plus')['ElDatePicker']
    ElRadioGroup: typeof import('element-plus')['ElRadioGroup']
    ElRadioButton: typeof import('element-plus')['ElRadioButton']
  }
}

export {}
