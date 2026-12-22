package com.aimobix.plus.vpn

/**
 * Lightweight DNS block-list of well-known ad / tracker domains.
 * Matching is by exact name or dot-suffix of the queried host.
 */
object DnsBlocklist {

    private val domains = setOf(
        // Global ad networks
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "google-analytics.com", "googletagmanager.com", "googletagservices.com",
        "adnxs.com", "adsrvr.org", "adriver.ru", "adroll.com", "ads.yahoo.com",
        "taboola.com", "outbrain.com", "criteo.com", "criteo.net", "pubmatic.com",
        "rubiconproject.com", "openx.net", "smartadserver.com", "moatads.com",
        "scorecardresearch.com", "quantserve.com", "zedo.com", "casalemedia.com",
        "yieldmo.com", "bidswitch.net", "sharethrough.com", "teads.tv",
        "media.net", "amazon-adsystem.com", "adcolony.com", "admob.com",
        // Analytics / trackers
        "mixpanel.com", "amplitude.com", "segment.io", "segment.com",
        "branch.io", "appsflyer.com", "adjust.com", "kochava.com",
        "chartboost.com", "applovin.com", "mopub.com", "inmobi.com",
        "vungle.com", "unityads.unity3d.com", "ironsrc.com", "supersonic.com",
        "crashlytics.com", "answers.shazam.com", "apptentive.com",
        "fullstory.com", "mouseflow.com", "hotjar.com", "crazyegg.com",
        "matomo.cloud", "clicky.com", "yandex-metrica.com", "mc.yandex.ru",
        // Social ad / tracking endpoints
        "ads-twitter.com", "analytics.tiktok.com", "ads.tiktok.com",
        "connect.facebook.net", "graph.instagram.com",
        // Iranian ad networks
        "adibads.com", "adslplus.ir", "iransamaneh.com", "yektanet.com",
        "nabzebazaar.com", "tajrobe.app", "bemarc.com"
    )

    fun shouldBlock(queryName: String): Boolean {
        val name = queryName.trim().trimEnd('.').lowercase()
        if (name.isEmpty()) return false
        return domains.any { name == it || name.endsWith(".$it") }
    }
}
