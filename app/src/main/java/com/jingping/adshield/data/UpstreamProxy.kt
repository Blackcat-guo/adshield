package com.jingping.adshield.data

/** 上游代理类型：本机直连、HTTP 代理、SOCKS5 代理。 */
enum class UpstreamType { DIRECT, HTTP, SOCKS5 }

/**
 * 其他 VPN 暴露在本机的代理入口。
 * 例如 Clash 的 127.0.0.1:7890、v2rayNG 的 127.0.0.1:10808。
 */
data class UpstreamProxy(
    val type: UpstreamType = UpstreamType.DIRECT,
    val host: String = "127.0.0.1",
    val port: Int = 7890
) {
    val enabled: Boolean
        get() = type != UpstreamType.DIRECT && host.isNotBlank() && port in 1..65535
}
