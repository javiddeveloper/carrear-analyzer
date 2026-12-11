package com.careear.analyzer.data.adapter.karboom

import android.net.Uri
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.adapter.DtoJobSiteAdapter
import com.careear.analyzer.data.model.JobPosting
import org.json.JSONArray
import org.json.JSONObject

/**
 * Karboom renders its pages on the server (Laravel + jQuery) with separate desktop and mobile
 * markup; the app's WebView gets the mobile one, so the scripts read both. A search is `/jobs?q={keyword}&page=n`,
 * 20 ads a page. The site has no sort option: results come by relevance, not by date.
 * Cards are `.js-job-position-card` with the ad URL in `data-href`.
 */
class KarboomAdapter : DtoJobSiteAdapter<KarboomJobDto>() {
    override val site = JobSites.KARBOOM

    override fun searchUrl(query: String, page: Int): String =
        "$BASE/jobs?q=${Uri.encode(query.trim())}&page=$page"

    override val extractionScript = """
        (function () {
          function txt(el) { return el ? el.textContent.replace(/\s+/g, ' ').trim() : ''; }
          var challenge = !!document.querySelector('#arvanRecaptcha, .redirect__captcha, #captcha_element');
          if (challenge) return JSON.stringify({ challenge: true });
          var list = document.querySelector('.js-job-list');
          if (!list) return JSON.stringify({ challenge: false, pending: true });
          var cards = list.querySelectorAll('.js-job-position-card');
          var items = [], seen = {};
          for (var i = 0; i < cards.length; i++) {
            var c = cards[i];
            var href = c.getAttribute('data-href') || '';
            var m = href.match(/\/jobs\/([a-z0-9]+)\//);
            if (!m || seen[m[1]]) continue;
            seen[m[1]] = true;
            var img = c.querySelector('img.company-logo');
            // Desktop: «.company-name» and a second row of tags. Mobile: plain spans
            // «company - city» and the tags in «.joc-card-tags».
            var spans = Array.prototype.map.call(
              c.querySelectorAll('.content-column .flex-center > span'), txt
            ).filter(function (s) { return s && s !== '-'; });
            var tagBox = c.querySelector('.joc-card-tags');
            var rows = c.querySelectorAll('.box-intro > .flex-between-center');
            if (!tagBox && rows.length > 1) tagBox = rows[1];
            var tags = tagBox
              ? tagBox.innerText.split('\n').map(function (s) { return s.trim(); }).filter(Boolean)
              : [];
            items.push({
              id: m[1],
              title: txt(c.querySelector('h3')),
              company: txt(c.querySelector('.company-name')) || spans[0] || '',
              location: spans.length > 1 ? spans[spans.length - 1] : '',
              tags: tags,
              posted: txt(c.querySelector('.date')),
              url: href.split('?')[0],
              logo: img ? (img.getAttribute('data-src') || img.src) : ''
            });
          }
          return JSON.stringify({ challenge: false, pending: false, hasNext: items.length >= 20, items: items });
        })()
    """.trimIndent()

    // Short facts are label/value rows; every <h3> heads a block (description, skills, benefits)
    // made of the siblings up to the next <h3>. Place and salary sit under the title.
    override val detailScript = """
        (function () {
          function txt(el) { return el ? el.textContent.replace(/\s+/g, ' ').trim() : ''; }
          function lines(el) {
            return el.innerText.split('\n').map(function (s) { return s.trim(); }).filter(Boolean);
          }
          var challenge = !!document.querySelector('#arvanRecaptcha, .redirect__captcha, #captcha_element');
          if (challenge) return JSON.stringify({ challenge: true });
          // Desktop uses <h1>, the mobile page (what the WebView gets) an <h2>.
          var h1 = document.querySelector('.job-position-title');
          var info = document.querySelector('.jop-position-info[data-tab="1"]');
          if (!h1 || !info) return JSON.stringify({ challenge: false, pending: true });
          var head = h1.closest('.js-company-data-box') || document;
          var facts = [], sections = [];
          var place = head.querySelector('a[href*="/jobs/"]');
          if (place) facts.push({ label: 'محل کار', value: txt(place).replace(/^-\s*/, '') });
          var salary = txt(head.querySelector('.kb-text-gray-medium'));
          if (salary) facts.push({ label: 'حقوق', value: salary });
          info.querySelectorAll('.job-detail-box .row').forEach(function (r) {
            if (r.children.length < 2) return;
            var label = txt(r.children[0]), value = lines(r.children[1]).join('، ');
            if (label && value) facts.push({ label: label, value: value });
          });
          var date = txt(document.querySelector('.date'));
          if (date) facts.push({ label: 'زمان انتشار', value: date });
          info.querySelectorAll('h3').forEach(function (h) {
            var body = [], n = h.nextElementSibling;
            while (n && n.tagName !== 'H3') { body = body.concat(lines(n)); n = n.nextElementSibling; }
            body = body.filter(function (l, i) { return body.indexOf(l) === i; });
            if (body.length) sections.push({ title: txt(h), body: body.join('\n') });
          });
          var logo = head.querySelector('img.company-logo');
          return JSON.stringify({
            challenge: false, pending: false,
            title: txt(h1),
            company: txt(head.querySelector('.company-name, a[href*="/companies/"]')),
            logo: logo ? (logo.getAttribute('data-src') || logo.src) : '',
            facts: facts, sections: sections
          });
        })()
    """.trimIndent()

    override fun parse(rawJson: String): RawPage<KarboomJobDto> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val tags = o.optJSONArray("tags") ?: JSONArray()
            KarboomJobDto(
                id = o.getString("id"),
                title = o.getString("title"),
                company = o.optString("company"),
                location = o.optString("location"),
                tags = (0 until tags.length()).map(tags::getString),
                posted = o.optString("posted"),
                url = o.getString("url"),
                logo = o.optString("logo"),
            )
        }
        return RawPage(items, root.optBoolean("hasNext"))
    }

    override fun toDomain(dto: KarboomJobDto) = JobPosting(
        siteId = site.id,
        id = dto.id,
        title = dto.title,
        company = dto.company.ifBlank { null },
        details = listOfNotNull(dto.location.ifBlank { null }) + dto.tags,
        postedAgo = dto.posted.ifBlank { null },
        url = if (dto.url.startsWith("http")) dto.url else BASE + dto.url,
        logoUrl = dto.logo.ifBlank { null },
    )

    private companion object {
        const val BASE = "https://karboom.io"
    }
}
