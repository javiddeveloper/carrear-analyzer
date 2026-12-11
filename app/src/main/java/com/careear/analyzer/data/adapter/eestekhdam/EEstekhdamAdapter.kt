package com.careear.analyzer.data.adapter.eestekhdam

import android.net.Uri
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.adapter.DtoJobSiteAdapter
import com.careear.analyzer.data.model.JobPosting
import org.json.JSONArray
import org.json.JSONObject

/**
 * e-Estekhdam is a Vue (Nuxt) app. A search lives at `/jobs/استخدام-برای-{keyword}`; while the
 * app boots the page can briefly show the general ad list, so results only count once the
 * heading reads «جستجو برای …». Cards don't show a posting date; the ad page does.
 */
class EEstekhdamAdapter : DtoJobSiteAdapter<EEstekhdamJobDto>() {
    override val site = JobSites.E_ESTEKHDAM

    override fun searchUrl(query: String, page: Int): String {
        val slug = "استخدام-برای-" + query.trim().replace(Regex("\\s+"), "-")
        return "$BASE/jobs/${Uri.encode(slug)}?sort=${Uri.encode("جدیدترین")}&page=$page"
    }

    override val extractionScript = """
        (function () {
          function txt(el) { return el ? el.textContent.replace(/\s+/g, ' ').trim() : ''; }
          function all(root, sel) {
            return Array.prototype.map.call(root.querySelectorAll(sel), txt).filter(Boolean);
          }
          var challenge = !!document.querySelector('#arvanRecaptcha, .redirect__captcha, #captcha_element');
          if (challenge) return JSON.stringify({ challenge: true });
          var heading = txt(document.querySelector('main h1'));
          var main = document.querySelector('main');
          var empty = !!main && /موردی یافت نشد/.test(main.innerText);
          var cards = document.querySelectorAll('main a.item-content');
          var items = [], seen = {};
          for (var i = 0; i < cards.length; i++) {
            var c = cards[i];
            var href = c.getAttribute('href') || '';
            var m = href.match(/^\/([a-z0-9]{5,8})-/);
            if (!m || seen[m[1]]) continue;
            seen[m[1]] = true;
            var img = c.querySelector('.logo img');
            items.push({
              id: m[1],
              title: txt(c.querySelector('.title')),
              company: txt(c.querySelector('.company')),
              badges: all(c, '.badges > span'),
              location: all(c, '.provinces span').join('، '),
              contract: all(c, '.contract span').join('، '),
              salary: txt(c.querySelector('.salary')),
              path: href.split('?')[0],
              logo: img ? img.src : ''
            });
          }
          var isSearch = heading.indexOf('جستجو برای') === 0;
          var pending = !isSearch || (items.length === 0 && !empty);
          return JSON.stringify({
            challenge: false, pending: pending,
            hasNext: items.length >= 20, items: isSearch ? items : []
          });
        })()
    """.trimIndent()

    // Facts are label/tag groups under the intro; every <h2> heads a block (requirements,
    // benefits, location). The company name comes from the logo's alt text.
    override val detailScript = """
        (function () {
          function txt(el) { return el ? el.textContent.replace(/\s+/g, ' ').trim() : ''; }
          var h1 = document.querySelector('h1');
          var content = document.querySelector('.job-content');
          if (!h1 || !content) return JSON.stringify({ challenge: false, pending: true });
          var facts = [], place = [];
          content.querySelectorAll('.no-space > div').forEach(function (d) {
            var label = txt(d.querySelector('.fw-bold'));
            var values = Array.prototype.map.call(d.querySelectorAll('.tags-round > *'), txt).filter(Boolean);
            if (!label || !values.length) return;
            // Province, city and area read better as one line.
            if (/^(استان|شهر|محدوده)$/.test(label)) {
              values.forEach(function (v) { if (place.indexOf(v) < 0) place.push(v); });
            } else {
              facts.push({ label: label, value: values.join('، ') });
            }
          });
          if (place.length) facts.unshift({ label: 'محل کار', value: place.join('، ') });
          var time = txt(document.querySelector('header time'));
          if (time) facts.push({ label: 'زمان انتشار', value: time });
          var sections = [];
          var intro = txt(content.querySelector('p'));
          if (intro) sections.push({ title: 'دربارهٔ آگهی', body: intro });
          content.querySelectorAll('h2').forEach(function (h) {
            var head = txt(h);
            if (head === 'محل کار' && place.length) return; // already a fact
            var tags = h.parentElement.querySelectorAll('.tags-round > span');
            var lines;
            if (tags.length) {
              // Benefits are separate tags; keep them apart.
              lines = [Array.prototype.map.call(tags, txt).filter(Boolean).join('، ')];
            } else {
              var body = h.parentElement.innerText.trim();
              if (body.indexOf(h.innerText.trim()) === 0) body = body.slice(h.innerText.trim().length).trim();
              lines = body.split('\n').map(function (s) { return s.trim(); }).filter(Boolean);
              lines = lines.filter(function (l, i) { return lines.indexOf(l) === i; });
            }
            if (lines.length && lines[0]) sections.push({ title: head, body: lines.join('\n') });
          });
          var logo = document.querySelector('main img[alt^="لوگو"]');
          return JSON.stringify({
            challenge: false, pending: false,
            title: txt(h1),
            company: logo ? logo.alt.replace(/^لوگو\s*/, '') : '',
            logo: logo ? logo.src : '',
            facts: facts, sections: sections
          });
        })()
    """.trimIndent()

    override fun parse(rawJson: String): RawPage<EEstekhdamJobDto> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val badges = o.optJSONArray("badges") ?: JSONArray()
            EEstekhdamJobDto(
                id = o.getString("id"),
                title = o.getString("title"),
                company = o.optString("company"),
                badges = (0 until badges.length()).map(badges::getString),
                location = o.optString("location"),
                contract = o.optString("contract"),
                salary = o.optString("salary"),
                path = o.getString("path"),
                logo = o.optString("logo"),
            )
        }
        return RawPage(items, root.optBoolean("hasNext"))
    }

    override fun toDomain(dto: EEstekhdamJobDto) = JobPosting(
        siteId = site.id,
        id = dto.id,
        title = dto.title,
        company = dto.company.ifBlank { null },
        details = listOfNotNull(
            "فوری".takeIf { it in dto.badges },
            dto.location.ifBlank { null },
            dto.contract.ifBlank { null },
            dto.salary.ifBlank { null },
        ),
        // Cards carry no date (only a «جدید» badge); the ad page shows it.
        postedAgo = null,
        url = BASE + dto.path,
        logoUrl = dto.logo.ifBlank { null }?.takeUnless { it.contains("company-emt-logo") },
    )

    private companion object {
        const val BASE = "https://www.e-estekhdam.com"
    }
}
