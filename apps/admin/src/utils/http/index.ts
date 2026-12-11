import Axios, {
  type AxiosInstance,
  type AxiosRequestConfig,
  type CustomParamsSerializer
} from "axios";
import type {
  PureHttpError,
  RequestMethods,
  PureHttpResponse,
  PureHttpRequestConfig
} from "./types.d";
import { stringify } from "qs";
import { message } from "@/utils/message";
import { notifyUserError } from "@/utils/errors";
import { getToken, formatToken } from "@/utils/auth";
import { getDeviceId, getDeviceName } from "@/utils/device";
import { useUserStoreHook } from "@/store/modules/user";

// 相关配置请参考：www.axios-js.com/zh-cn/docs/#axios-request-config-1
const defaultConfig: AxiosRequestConfig = {
  // 所有请求统一加 /api 前缀，由 vite proxy 转发到后端
  baseURL: "/api",
  // 请求超时时间
  timeout: 10000,
  headers: {
    Accept: "application/json, text/plain, */*",
    "Content-Type": "application/json",
    "X-Requested-With": "XMLHttpRequest"
  },
  // 数组格式参数序列化（https://github.com/axios/axios/issues/5142）
  paramsSerializer: {
    serialize: stringify as unknown as CustomParamsSerializer
  }
};

/** 多端会话头（后端 DeviceContextResolver 契约）：每台浏览器一个设备；管理台登录记 ADMIN，其余记 WEB */
function deviceHeaders(url?: string): Record<string, string> {
  return {
    "X-Client-Device": getDeviceId(),
    "X-Client-Platform": url?.includes("/auth/login") ? "ADMIN" : "WEB",
    "X-Client-Device-Name": getDeviceName()
  };
}

class PureHttp {
  constructor() {
    this.httpInterceptorsRequest();
    this.httpInterceptorsResponse();
  }

  /** `token`过期后，暂存待执行的请求（存储 resolve/reject 以便失败时 reject） */
  private static requests: Array<{
    resolve: (value: any) => void;
    reject: (error: any) => void;
    config: PureHttpRequestConfig;
  }> = [];

  /** 防止重复刷新`token` */
  private static isRefreshing = false;

  /** 初始化配置对象 */
  private static initConfig: PureHttpRequestConfig = {};

  /** 保存当前`Axios`实例对象 */
  private static axiosInstance: AxiosInstance = Axios.create(defaultConfig);

  /** 重连原始请求 */
  private static retryOriginalRequest(config: PureHttpRequestConfig) {
    return new Promise((resolve, reject) => {
      PureHttp.requests.push({ resolve, reject, config });
    });
  }

  /** 请求拦截 */
  private httpInterceptorsRequest(): void {
    PureHttp.axiosInstance.interceptors.request.use(
      async (config: PureHttpRequestConfig): Promise<any> => {
        // 设备头先注入：登录、刷新、白名单请求同样要带，否则后端按随机设备建会话
        Object.assign(config.headers, deviceHeaders(config.url));
        // 优先判断post/get等方法是否传入回调，否则执行初始化设置等回调
        if (typeof config.beforeRequestCallback === "function") {
          config.beforeRequestCallback(config);
          return config;
        }
        if (PureHttp.initConfig.beforeRequestCallback) {
          PureHttp.initConfig.beforeRequestCallback(config);
          return config;
        }
        /** 请求白名单，放置一些不需要`token`的接口（通过设置请求白名单，防止`token`过期后再请求造成的死循环问题） */
        const whiteList = ["/refresh-token", "/login", "/auth/refresh"];
        return whiteList.some(url => config.url.endsWith(url))
          ? config
          : new Promise(resolve => {
              const data = getToken();
              if (data) {
                const now = new Date().getTime();
                const expired = parseInt(data.expires) - now <= 0;
                if (expired) {
                  if (!PureHttp.isRefreshing) {
                    PureHttp.isRefreshing = true;
                    // token过期刷新
                    useUserStoreHook()
                      .handRefreshToken({ refreshToken: data.refreshToken })
                      .then(res => {
                        const token = res.data.accessToken;
                        // ✅ 用新 token 重新发送所有 pending 请求
                        PureHttp.requests.forEach(({ resolve, config }) => {
                          config.headers["Authorization"] = formatToken(token);
                          resolve(config);
                        });
                        PureHttp.requests = [];
                      })
                      .catch(_err => {
                        // ✅ 关键修复：刷新失败时也 reject 所有 pending 请求，不卡死
                        PureHttp.requests.forEach(({ reject }) => {
                          reject(new Error("token refresh failed"));
                        });
                        PureHttp.requests = [];
                        useUserStoreHook().logOut();
                        message("登录已过期，请重新登录", {
                          type: "warning"
                        });
                      })
                      .finally(() => {
                        PureHttp.isRefreshing = false;
                      });
                  }
                  resolve(PureHttp.retryOriginalRequest(config));
                } else {
                  config.headers["Authorization"] = formatToken(
                    data.accessToken
                  );
                  resolve(config);
                }
              } else {
                resolve(config);
              }
            });
      },
      error => {
        return Promise.reject(error);
      }
    );
  }

  /** 响应拦截 */
  private httpInterceptorsResponse(): void {
    const instance = PureHttp.axiosInstance;
    instance.interceptors.response.use(
      (response: PureHttpResponse) => {
        const $config = response.config;
        // 优先判断post/get等方法是否传入回调，否则执行初始化设置等回调
        if (typeof $config.beforeResponseCallback === "function") {
          $config.beforeResponseCallback(response);
          return response.data;
        }
        if (PureHttp.initConfig.beforeResponseCallback) {
          PureHttp.initConfig.beforeResponseCallback(response);
          return response.data;
        }
        return response.data;
      },
      (error: PureHttpError) => {
        const $error = error;
        $error.isCancelRequest = Axios.isCancel($error);

        if (!$error.isCancelRequest) {
          const status = $error.response?.status;
          const bizCode = ($error.response?.data as { code?: number })?.code;
          const url = $error.config?.url ?? "";

          // 401：后端 SecurityConfig.authenticationEntryPoint 或 GlobalExceptionHandler 返回
          // 触发场景：token 过期、Redis session 失效、token 被服务端清掉、未带 Authorization 头
          // 处理：清本地 token + 跳登录页，避免页面停在受保护路由空转
          if (status === 401 || bizCode === 401) {
            // 防抖：refresh-token 接口本身的 401 由请求拦截器的 refresh 链路处理，不重复跳
            if (!url.endsWith("/refresh-token") && !url.endsWith("/login")) {
              message("登录已过期，请重新登录", {
                type: "warning"
              });
              useUserStoreHook().logOut();
            }
          } else if (!($error.config as PureHttpRequestConfig)?.silent) {
            // 非 401 的失败：这里统一兜底提示，保证「有报错一定有提示」。
            // 页面自己 catch 后用 userFacingError 处理的，由 notifyUserError 去重避免重复弹。
            // 后台轮询/心跳类请求传 silent: true 跳过，避免服务不可用时反复弹窗。
            notifyUserError(
              ($error.response?.data as { message?: string })?.message,
              "操作失败，请稍后重试",
              text => message(text, { type: "error" })
            );
          }
        }
        return Promise.reject($error);
      }
    );
  }

  /** 通用请求工具函数 */
  public request<T>(
    method: RequestMethods,
    url: string,
    param?: AxiosRequestConfig,
    axiosConfig?: PureHttpRequestConfig
  ): Promise<T> {
    const config = {
      method,
      url,
      ...param,
      ...axiosConfig
    } as PureHttpRequestConfig;

    // 单独处理自定义请求/响应回调
    return new Promise((resolve, reject) => {
      PureHttp.axiosInstance
        .request(config)
        .then((response: undefined) => {
          resolve(response);
        })
        .catch(error => {
          reject(error);
        });
    });
  }

  /** 单独抽离的`post`工具函数 */
  public post<T, P>(
    url: string,
    params?: AxiosRequestConfig<P>,
    config?: PureHttpRequestConfig
  ): Promise<T> {
    return this.request<T>("post", url, params, config);
  }

  /** 单独抽离的`get`工具函数 */
  public get<T, P>(
    url: string,
    params?: AxiosRequestConfig<P>,
    config?: PureHttpRequestConfig
  ): Promise<T> {
    return this.request<T>("get", url, params, config);
  }
}

export const http = new PureHttp();
