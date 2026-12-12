/*
 * Copyright 2026 Oops Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.common.oops.core.domain

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject

/**
 * Pure Kotlin use case implementing Firefox's `StripOnShare` / `URLQueryStringStripper`
 * (`StripForCopyOrShareInternal`) rules to strip tracking query parameters when copying a link
 * while preserving functional parameters, fragments, percent-encoding, and non-HTTP(S) URLs.
 */
class CleanLinkUrlUseCase @Inject constructor() {

    private data class SiteStripRule(
        val queryParams: Set<String>,
        val hosts: Set<String> = emptySet(),
        val schemelessSites: Set<String> = emptySet(),
    )

    operator fun invoke(rawUrl: String): String = stripInternal(rawUrl, allowNested = true)

    private fun stripInternal(rawUrl: String, allowNested: Boolean): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return rawUrl

        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return rawUrl
        val scheme = parsed.scheme?.lowercase(Locale.ROOT) ?: return rawUrl
        if (scheme != "http" && scheme != "https") return rawUrl

        val rawQuery = parsed.rawQuery
        if (rawQuery.isNullOrEmpty()) return rawUrl

        val host = parsed.host?.lowercase(Locale.ROOT).orEmpty()
        if (host.isEmpty()) return rawUrl
        val schemelessSite = extractSchemelessSite(host)

        val segments = rawQuery.split('&')
        val keptSegments = ArrayList<String>(segments.size)
        var stripCount = 0

        for (segment in segments) {
            if (segment.isEmpty()) continue
            val eqIdx = segment.indexOf('=')
            val rawName = if (eqIdx >= 0) segment.substring(0, eqIdx) else segment
            val decodedName = decodeSafe(rawName).lowercase(Locale.ROOT)

            if (shouldStripParam(host, schemelessSite, decodedName, rawName.lowercase(Locale.ROOT))) {
                stripCount++
                continue
            }

            if (allowNested && eqIdx >= 0) {
                val rawValue = segment.substring(eqIdx + 1)
                val decodedValue = decodeSafe(rawValue)
                if (decodedValue.startsWith("http://", ignoreCase = true) ||
                    decodedValue.startsWith("https://", ignoreCase = true)
                ) {
                    val strippedNested = stripInternal(decodedValue, allowNested = false)
                    if (strippedNested != decodedValue) {
                        stripCount++
                        val reEncoded = URLEncoder.encode(strippedNested, Charsets.UTF_8.name())
                            .replace("+", "%20")
                        keptSegments += "$rawName=$reEncoded"
                        continue
                    }
                }
            }
            keptSegments += segment
        }

        if (stripCount == 0) return rawUrl

        return rebuildUrlPreservingParts(trimmed, keptSegments.joinToString("&"))
    }

    private fun shouldStripParam(
        host: String,
        schemelessSite: String,
        decodedNameLower: String,
        rawNameLower: String,
    ): Boolean {
        if (decodedNameLower in GLOBAL_TRACKING_PARAMS || rawNameLower in GLOBAL_TRACKING_PARAMS) {
            return true
        }
        return SITE_RULES.any { rule ->
            val hostMatch = (host.isNotEmpty() && host in rule.hosts) ||
                (schemelessSite.isNotEmpty() && schemelessSite in rule.schemelessSites)
            hostMatch && (decodedNameLower in rule.queryParams || rawNameLower in rule.queryParams)
        }
    }

    private fun rebuildUrlPreservingParts(originalUrl: String, newRawQuery: String): String {
        val hashIndex = originalUrl.indexOf('#')
        val withoutFragment = if (hashIndex >= 0) originalUrl.substring(0, hashIndex) else originalUrl
        val fragmentPart = if (hashIndex >= 0) originalUrl.substring(hashIndex) else ""

        val queryIndex = withoutFragment.indexOf('?')
        val basePart = if (queryIndex >= 0) withoutFragment.substring(0, queryIndex) else withoutFragment

        return if (newRawQuery.isEmpty()) {
            basePart + fragmentPart
        } else {
            "$basePart?$newRawQuery$fragmentPart"
        }
    }

    private fun decodeSafe(value: String): String = runCatching {
        URLDecoder.decode(value.replace("+", "%2B"), Charsets.UTF_8.name())
    }.getOrDefault(value)

    private fun extractSchemelessSite(host: String): String {
        val clean = host.trim().lowercase(Locale.ROOT).removePrefix("www.")
        val parts = clean.split('.').filter { it.isNotEmpty() }
        if (parts.size <= 2) return clean
        val last = parts.last()
        val secondLast = parts[parts.size - 2]
        val isMultiPartTld = last.length == 2 && secondLast in MULTI_PART_TLDS && parts.size >= 3
        return if (isMultiPartTld) parts.takeLast(3).joinToString(".") else parts.takeLast(2).joinToString(".")
    }

    private companion object {
        val MULTI_PART_TLDS = setOf("co", "com", "org", "net", "gov", "edu", "ac")

        // Sourced from mozilla-firefox/firefox: toolkit/components/antitracking/StripOnShareLists/MPL2/StripOnShare.json
        val GLOBAL_TRACKING_PARAMS = setOf(
            "_gl", "li_fat_id",
            "utm_ad", "utm_affiliate", "utm_brand", "utm_campaign", "utm_campaignid",
            "utm_channel", "utm_cid", "utm_content", "utm_creative", "utm_emcid",
            "utm_emmid", "utm_id", "utm_id_", "utm_keyword", "utm_medium",
            "utm_name", "utm_place", "utm_product", "utm_pubreferrer", "utm_reader",
            "utm_referrer", "utm_serial", "utm_session", "utm_siteid", "utm_social",
            "utm_social-type", "utm_source", "utm_supplier", "utm_swu", "utm_term",
            "utm_umguk", "utm_userid", "utm_viz_id", "utm_creative_format",
            "utm_klaviyo_id", "utm_marketing_tactic", "utm_source_platform",
            "vero_conv", "ymid", "var", "s_cid",
            "hsa_grp", "hsa_cam", "hsa_src", "hsa_ad", "hsa_acc", "hsa_kw",
            "hsa_tgt", "hsa_ver", "hsa_la", "hsa_ol", "hsa_net", "hsa_mt",
            "wt_mc", "__hsfp", "__hssc", "__hstc", "_branch_match_id",
            "_bta_c", "_bta_tid", "_ga", "_hsenc", "_hsmi", "_ke", "_kx",
            "_su_rec", "_su_rec_id", "adgroupid", "adid", "adtype",
            "bg_aid_k", "bg_aid_v", "bg_campaign", "bg_kw", "bg_source", "bg_source_id",
            "channable", "cto_pld", "dm_i", "ef_id", "epik", "fbadid", "fbc_id",
            "fbclid", "h_ad_id", "hsCtaTracking".lowercase(Locale.ROOT), "im_ref",
            "klar_adid", "klar_cpid", "klar_source",
            "matomo_campaign", "matomo_cid", "matomo_content", "matomo_group",
            "matomo_keyword", "matomo_medium", "matomo_placement", "matomo_source",
            "mc_cid", "mc_eid", "meta_placement", "meta_site_source", "mkwid", "msclkid",
            "mtm_campaign", "mtm_cid", "mtm_content", "mtm_group", "mtm_keyword",
            "mtm_medium", "mtm_placement", "mtm_source",
            "nb_adtype", "nb_ap", "nb_expid_meta", "nb_fii", "nb_klid", "nb_kwd",
            "nb_li_ms", "nb_lp_ms", "nb_mi", "nb_mt", "nb_pc", "nb_pi",
            "nb_placement", "nb_ppi", "nb_ti", "nbt", "ndclid", "padid", "pcrid",
            "piwik_campaign", "piwik_keyword", "piwik_kwd",
            "pk_campaign", "pk_cid", "pk_content", "pk_keyword", "pk_kwd", "pk_medium", "pk_source",
            "pl_gc", "redirect_log_mongo_id", "redirect_mongo_id", "rtbhc", "rtid",
            "s_kwcid", "sb_referer_host", "scadid", "sccid", "srsltid",
            "trk_contact", "trk_module", "trk_msg", "trk_sid",
            "ttadid", "ttclid", "tw_adid", "tw_campaign", "tw_content",
            "tw_kwdid", "tw_source", "tw_term", "twclid", "yclid",
            "gclsrc", "gpromocode", "gqt", "gad_campaignid", "gad_source",
            "gbraid", "wbraid", "gadid", "gclid",
            "cq_cmp", "cq_con", "cq_med", "cq_net", "cq_plac", "cq_plt", "cq_src", "cq_term",
        )

        val SITE_RULES = listOf(
            SiteStripRule(
                queryParams = setOf("ref_src", "ref_url"),
                schemelessSites = setOf("twitter.com", "x.com"),
            ),
            SiteStripRule(
                queryParams = setOf("igshid", "ig_rid"),
                schemelessSites = setOf("instagram.com"),
            ),
            SiteStripRule(
                queryParams = setOf(
                    "__mk_de_de", "aaxitk", "content-id", "creativeid", "crid",
                    "dib", "dib_tag", "eac_id", "eac_link", "eac_selected",
                    "hsa_cr_id", "ipredirectfrom", "ipredirectoriginalurl",
                    "keywords", "lp_asins", "lp_query", "lp_slot",
                    "overridebasecountry", "pageloadid", "pd_rd_plhdr",
                    "pd_rd_r", "pd_rd_w", "pd_rd_wg", "pf_rd_r", "pf_rd_p",
                    "plink", "psc", "ref", "ref_", "ref_pageloadid",
                    "sbo", "social_share", "source_code", "sprefix",
                    "s_prefix", "sp_csd", "sr", "store_ref",
                ),
                hosts = setOf("www.amazon.com.be"),
                schemelessSites = setOf(
                    "amazon.com", "amazon.de", "amazon.nl", "amazon.fr", "amazon.co.jp",
                    "amazon.in", "amazon.es", "amazon.ac", "amazon.cn", "amazon.eg",
                    "amazon.co.uk", "amazon.it", "amazon.pl", "amazon.sg", "amazon.ca",
                    "amazon.com.au", "amazon.com.br", "amazon.com.mx", "amazon.com.tr",
                    "amazon.sa", "amazon.ae", "amazon.se", "amazon.ie", "amazon.co.za",
                    "audible.com", "audible.co.uk", "audible.de", "audible.fr",
                    "audible.it", "audible.ca", "audible.com.au", "audible.co.jp",
                    "audible.in", "audible.es", "audible.com.br",
                ),
            ),
            SiteStripRule(
                queryParams = setOf("share"),
                schemelessSites = setOf("handelsblatt.com"),
            ),
            SiteStripRule(
                queryParams = setOf("sp_atk", "xptdk"),
                schemelessSites = setOf(
                    "shopee.co.id", "shopee.tw", "shopee.vn", "shopee.ph",
                    "shopee.com.my", "shopee.sg", "shopee.com.br", "shopee.com.mx",
                    "shopee.com.co", "shopee.cl",
                ),
            ),
            SiteStripRule(
                queryParams = setOf("extparam"),
                schemelessSites = setOf("tokopedia.com"),
            ),
            SiteStripRule(
                queryParams = setOf("si"),
                schemelessSites = setOf("spotify.com"),
            ),
            SiteStripRule(
                queryParams = setOf("eventorigin", "recid", "recsource", "searchid"),
                schemelessSites = setOf("meetup.com"),
            ),
            SiteStripRule(
                queryParams = setOf("__cft__[0]", "__cft__%5b0%5d", "__tn__"),
                schemelessSites = setOf("facebook.com"),
            ),
            SiteStripRule(
                queryParams = setOf("wprov"),
                schemelessSites = setOf(
                    "wikipedia.org",
                    "wikimedia.org",
                    "mediawiki.org",
                    "w.wiki",
                    "wikidata.org",
                    "wikifunctions.org",
                ),
            ),
            SiteStripRule(
                queryParams = setOf("spm_id_from", "broadcast_type", "is_room_feed", "live_from"),
                schemelessSites = setOf("bilibili.com"),
            ),
            SiteStripRule(
                queryParams = setOf("hmb_source", "hmb_medium", "hmb_campaign"),
                schemelessSites = setOf("humblebundle.com"),
            ),
            SiteStripRule(
                queryParams = setOf("rcm", "ebp", "alternatechannel", "origin", "lipi", "isjobsearch"),
                schemelessSites = setOf("linkedin.com"),
            ),
            SiteStripRule(
                queryParams = setOf("customid", "toolid"),
                schemelessSites = setOf(
                    "ebay.at", "ebay.ba", "ebay.com", "ebay.com.au", "ebay.com.hk",
                    "ebay.com.my", "ebay.com.ph", "ebay.com.sg", "ebay.com.tw",
                    "ebay.co.uk", "ebay.co.jp", "ebay.co.kr", "ebay.de", "ebay.fr",
                    "ebay.it", "ebay.es", "ebay.ca", "ebay.nl", "ebay.be", "ebay.ch",
                    "ebay.cn", "ebay.ie", "ebay.pl",
                ),
            ),
        )
    }
}
