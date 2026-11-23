// Inspira UI Tailwind 插件合并注册器
// @inspira-ui/plugins 命名导出多个 plugin 对象（addBackgrounds / addVariablesForColors），
// Tailwind v4 的 @plugin 指令要求模块默认导出为单个 plugin，故在此合并。
import plugin from "tailwindcss/plugin";
import { addBackgrounds, addVariablesForColors } from "@inspira-ui/plugins";

export default plugin(function (api) {
  addBackgrounds.handler(api);
  addVariablesForColors.handler(api);
});