package com.careear.analyzer.data.adapter.irantalent

import android.net.Uri
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.adapter.DtoJobSiteAdapter
import com.careear.analyzer.data.model.JobPosting
import org.json.JSONArray
import org.json.JSONObject

/**
 * IranTalent is an Angular app rendered on the server, so cards are usually there on load.
 * `sortBy=lived_at` is «جدید ترین»; about 30 ads per page. Promoted («ارتقا یافته») ads are
 * pinned on top of the first page whatever the sort.
 */
class IranTalentAdapter : DtoJobSiteAdapter<IranTalentJobDto>() {
    override val site = JobSites.IRANTALENT

    override fun searchUrl(query: String, page: Int): String =
        "$BASE/jobs/search?title=${Uri.encode(query.trim())}&sortBy=lived_at&page=$page"

    override val extractionScript = """
        (function () {
          function txt(el) { return el ? el.textContent.replace(/\s+/g, ' ').trim() : ''; }
          function toLatin(s) {
            return s.replace(/[۰-۹]/g, function (d) { return d.charCodeAt(0) - 0x06F0; });
          }
          var challenge = !!document.querySelector('#arvanRecaptcha, .redirect__captcha, #captcha_element');
          if (challenge) return JSON.stringify({ challenge: true });
          var countEl = Array.prototype.find.call(document.querySelectorAll('span, div, p'), function (e) {
            return e.children.length === 0 && /^\s*[\d۰-۹,]+\s*نتیجه\s*$/.test(e.textContent);
          });
          var count = countEl ? parseInt(toLatin(txt(countEl)).replace(/,/g, ''), 10) : NaN;
          var cards = document.querySelectorAll('a.position[href^="/job/"]');
          var items = [], seen = {};
          for (var i = 0; i < cards.length; i++) {
            var c = cards[i];
            var path = c.getAttribute('href').split('?')[0];
            var m = path.match(/\/(\d+)$/);
            if (!m || seen[m[1]]) continue;
            seen[m[1]] = true;
            var info = c.querySelector('.job-info');
            var loc = txt(c.querySelector('.location'));
            var details = [], posted = '';
            if (info) {
              var spans = info.querySelectorAll(':scope > span');
              for (var j = 0; j < spans.length; j++) {
                var t = txt(spans[j]);
                if (!t || t === loc) continue;
                if (/پیش|امروز|دیروز|ماه|هفته/.test(t) && !/تومان/.test(t)) posted = t; else details.push(t);
              }
            }
            c.querySelectorAll('.badges span').forEach(function (b) {
              var t = txt(b);
              if (t && t !== 'ارتقا یافته' && details.indexOf(t) < 0) details.push(t);
            });
            var img = c.querySelector('.position-image img');
            items.push({
              id: m[1],
              title: txt(c.querySelector('.position-title')),
              company: txt(c.querySelector('.brand-name')),
              location: loc,
              details: details,
              posted: posted,
              boosted: !!c.querySelector('.boosted'),
              path: path,
              logo: img ? img.src : ''
            });
          }
          var page = parseInt(new URLSearchParams(location.search).get('page') || '1', 10);
          var pending = items.length === 0 && !(count === 0);
          var hasNext = isNaN(count) ? items.length >= 25 : page * 30 < count;
          return JSON.stringify({ challenge: false, pending: pending, hasNext: hasNext, items: items });
        })()
    """.trimIndent()

    // Facts are «label + list» pairs (employment type, job group, education, level, salary);
    // the description is one block whose «...:» lines head its parts.
    override val detailScript = """
        (function () {
          function txt(el) { return el ? el.textContent.replace(/\s+/g, ' ').trim() : ''; }
          var h1 = document.querySelector('h1');
          var desc = document.querySelector('p.description.pre-wrap, div.description.pre-wrap');
          if (!h1 || !desc) return JSON.stringify({ challenge: false, pending: true });
          var facts = [], seen = {};
          var place = txt(h1.parentElement.querySelector('span.color-gray'));
          if (place) { facts.push({ label: 'محل کار', value: place }); seen['محل کار'] = true; }
          document.querySelectorAll('p + ul').forEach(function (ul) {
            var label = txt(ul.previousElementSibling);
            if (!label || seen[label] || label.length > 30) return;
            var values = Array.prototype.map.call(ul.querySelectorAll('li'), txt).filter(Boolean);
            if (!values.length) return;
            seen[label] = true;
            facts.push({ label: label, value: values.join('، ') });
          });
          var posted = Array.prototype.find.call(document.querySelectorAll('p, span'), function (e) {
            return e.children.length === 0 && /منتشر شده\s*$/.test(e.textContent);
          });
          if (posted) facts.push({ label: 'زمان انتشار', value: txt(posted).replace(/\s*منتشر شده\s*$/, '') });
          var sections = [], cur = { title: 'توضیحات', lines: [] };
          desc.innerText.split('\n').map(function (s) { return s.trim(); }).filter(Boolean).forEach(function (l) {
            if (/[:：]$/.test(l) && l.length < 60) {
              if (cur.lines.length) sections.push({ title: cur.title, body: cur.lines.join('\n') });
              cur = { title: l.replace(/[:：]$/, '').trim(), lines: [] };
            } else {
              cur.lines.push(l);
            }
          });
          if (cur.lines.length) sections.push({ title: cur.title, body: cur.lines.join('\n') });
          var logo = document.querySelector('img.company-logo');
          var company = h1.parentElement.querySelector('a[href^="/company/"]');
          return JSON.stringify({
            challenge: false, pending: false,
            title: txt(h1), company: txt(company), logo: logo ? logo.src : '',
            facts: facts, sections: sections
          });
        })()
    """.trimIndent()

    override fun parse(rawJson: String): RawPage<IranTalentJobDto> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val details = o.optJSONArray("details") ?: JSONArray()
            IranTalentJobDto(
                id = o.getString("id"),
                title = o.getString("title"),
                company = o.optString("company"),
                location = o.optString("location"),
                details = (0 until details.length()).map(details::getString),
                posted = o.optString("posted"),
                boosted = o.optBoolean("boosted"),
                path = o.getString("path"),
                logo = o.optString("logo"),
            )
        }
        return RawPage(items, root.optBoolean("hasNext"))
    }

    override fun toDomain(dto: IranTalentJobDto) = JobPosting(
        siteId = site.id,
        id = dto.id,
        title = dto.title,
        company = dto.company.ifBlank { null },
        details = listOfNotNull(
            "ویژه".takeIf { dto.boosted },
            dto.location.ifBlank { null },
        ) + dto.details,
        postedAgo = dto.posted.ifBlank { null },
        url = BASE + dto.path,
        // Cards serve AVIF, which older Androids can't decode; the same path without
        // `.avif` is the original image. The «no logo» placeholder is dropped.
        logoUrl = dto.logo.ifBlank { null }
            ?.takeUnless { it.contains("no-logo") }
            ?.replace(".avif", ""),
    )

    private companion object {
        const val BASE = "https://www.irantalent.com"
    }
}
