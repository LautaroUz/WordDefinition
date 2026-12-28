package com.lautarouz.worddefinition.data

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.SocketException

/** Mobile data and VPNs can have private addresses too, but nobody at the table can reach them. */
private val unreachable = listOf("rmnet", "ccmni", "pdp", "tun", "ppp", "dummy", "clat", "v4-")

/** Wi-Fi first, then hotspots, then whatever else. */
private val preferred = listOf("wlan", "swlan", "ap", "softap")

/** Takes pairs of interface name and private IPv4 address, and returns the addresses to offer. */
fun rankAddresses(found: List<Pair<String, String>>): List<String> = found
    .filter { (name, _) -> unreachable.none { name.startsWith(it) } }
    .sortedBy { (name, _) ->
        preferred.indexOfFirst { name.startsWith(it) }.let { if (it < 0) preferred.size else it }
    }
    .map { it.second }
    .distinct()

/**
 * Looks at every interface, not only the active network: with the hotspot on, that may be mobile
 * data.
 */
fun localAddresses(): List<String> = try {
    rankAddresses(
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { network ->
                network.inetAddresses.toList()
                    .filterIsInstance<Inet4Address>()
                    .filter { it.isSiteLocalAddress }
                    .mapNotNull { address -> address.hostAddress?.let { network.name to it } }
            }
    )
} catch (_: SocketException) {
    emptyList()
}
