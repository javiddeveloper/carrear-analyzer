package com.careear.analyzer.data.adapter.jobinja

import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.adapter.DtoJobSiteAdapter
import com.careear.analyzer.data.model.JobPosting
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

class JobinjaAdapter : DtoJobSiteAdapter<JobinjaJobDto>() {
    override val site = JobSites.JOBINJA

    override fun searchUrl(query: String, page: Int): String {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        return "https://jobinja.ir/jobs?filters%5Bkeywords%5D%5B0%5D=$q&sort_by=published_at_desc&page=$page"
    }

    // Job ad links look like /companies/<company>/jobs/<code>/<slug>.
    // Known list markup is used when present; otherwise falls back to any such link.
    override val extractionScript = """
        (function () {
          function txt(el) { return el ? el.textContent.replace(/\s+/g, ' ').trim() : ''; }
          var challenge = !!document.querySelector('#arvanRecaptcha, .redirect__captcha, #captcha_element');
          var items = [], seen = {};
          var links = document.querySelectorAll('a.c-jobListView__titleLink, a[href*="/jobs/"]');
          for (var i = 0; i < links.length; i++) {
            var a = links[i];
            var m = a.href.match(/\/companies\/([^\/]+)\/jobs\/([^\/?#]+)/);
            if (!m || seen[m[2]]) continue;
            var title = txt(a);
            if (!title) continue;
            seen[m[2]] = true;
            var box = a.closest('li') || a.closest('.o-listView__itemWrap') || a.parentElement;
            var meta = [];
            var metaEls = box ? box.querySelectorAll('.c-jobListView__metaItem') : [];
            for (var j = 0; j < metaEls.length; j++) { var t = txt(metaEls[j]); if (t) meta.push(t); }
            var posted = box ? txt(box.querySelector('.c-jobListView__passedDays')) : '';
            if (posted) title = title.replace(posted, '').trim();
            var img = box ? box.querySelector('img') : null;
            var logo = img ? (img.getAttribute('data-src') || img.src || '') : '';
            items.push({ code: m[2], company: m[1], title: title, meta: meta, posted: posted, url: a.href.split('?')[0], logo: logo });
          }
          var cur = parseInt(new URLSearchParams(location.search).get('page') || '1', 10);
          var hasNext = !!document.querySelector('a[rel="next"], a[href*="page=' + (cur + 1) + '"]');
          return JSON.stringify({ challenge: challenge && items.length === 0, hasNext: hasNext, items: items });
        })()
    """.trimIndent()

    // Facts are the info box (label + tags); sections are the titled text boxes of the ad.
    // Falls back to generic headings when the known markup isn't there.
    override val detailScript = """
        (function () {
          function txt(el) { return el ? el.innerText.replace(/[ \t]+/g, ' ').trim() : ''; }
          var challenge = !!document.querySelector('#arvanRecaptcha, .redirect__captcha, #captcha_element');
          if (challenge) return JSON.stringify({ challenge: true });
          var title = txt(document.querySelector('.c-jobView__titleText, .c-jobView__title h1, h1, h2'));
          var company = txt(document.querySelector('.c-companyHeader__name, .c-companyHeader__title'));
          var logoImg = document.querySelector('.c-companyHeader__logoImage, .c-companyHeader__logo img, img[src*="logo"]');
          var facts = [];
          document.querySelectorAll('.c-infoBox__item').forEach(function (it) {
            var label = txt(it.querySelector('.c-infoBox__itemTitle'));
            var tags = Array.prototype.map.call(it.querySelectorAll('.c-infoBox__itemTags .tags__item, .tags__item'), txt).filter(Boolean);
            var value = tags.length ? tags.join('، ') : txt(it).replace(label, '').trim();
            if (label) facts.push({ label: label, value: value });
          });
          var sections = [];
          document.querySelectorAll('.o-box__title, .c-jobView h2, .c-jobView h3, .c-jobView h4').forEach(function (h) {
            var head = txt(h);
            var next = h.nextElementSibling;
            var body = next ? txt(next) : '';
            if (head && body && !sections.some(function (s) { return s.title === head; })) sections.push({ title: head, body: body });
          });
          // The company header: its page on Jobinja, then industry, size and website as short items.
          var about = {};
          var hdr = document.querySelector('.c-companyHeader');
          if (hdr) {
            hdr.querySelectorAll('a[href]').forEach(function (a) {
              var h = a.href.split('?')[0];
              if (!about.companyPage && /jobinja\.ir\/companies\/[^\/]+\/?$/.test(h)) about.companyPage = h;
              else if (!about.website && /^https?:/.test(h) && h.indexOf('jobinja') < 0) about.website = a.href;
            });
            hdr.querySelectorAll('.c-companyHeader__metaItem, .c-companyHeader__meta > *').forEach(function (it) {
              var t = txt(it);
              if (!t) return;
              if (/تاسیس|تأسیس/.test(t)) about.founded = about.founded || t.replace(/.*(تاسیس|تأسیس)\s*(در|سال)?\s*/, '').trim();
              else if (/نفر/.test(t)) about.size = about.size || t;
              else if (/^(https?:\/\/)?[\w.-]+\.[a-z]{2,}(\/\S*)?$/i.test(t)) about.website = about.website || (/^http/.test(t) ? t : 'https://' + t);
              else about.industry = about.industry || t;
            });
          }
          if (!about.companyPage) { var m = location.pathname.match(/^\/companies\/[^\/]+/); if (m) about.companyPage = location.origin + m[0]; }
          return JSON.stringify({
            challenge: false, pending: !title,
            title: title, company: company, logo: logoImg ? (logoImg.getAttribute('data-src') || logoImg.src) : '',
            facts: facts, sections: sections, about: about
          });
        })()
    """.trimIndent()

    override fun parse(rawJson: String): RawPage<JobinjaJobDto> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val meta = o.optJSONArray("meta") ?: JSONArray()
            JobinjaJobDto(
                code = o.getString("code"),
                companySlug = o.optString("company"),
                title = o.getString("title"),
                meta = (0 until meta.length()).map(meta::getString),
                passedDays = o.optString("posted"),
                url = o.getString("url"),
                logo = o.optString("logo"),
            )
        }
        return RawPage(items, root.optBoolean("hasNext"))
    }

    override fun toDomain(dto: JobinjaJobDto) = JobPosting(
        siteId = site.id,
        id = dto.code,
        title = dto.title,
        // On Jobinja the first meta item is the company name; fall back to the URL slug.
        company = (dto.meta.firstOrNull() ?: dto.companySlug.replace('-', ' ')).ifBlank { null },
        details = dto.meta.drop(1),
        postedAgo = dto.passedDays.trim('(', ')', ' ').ifBlank { null },
        url = dto.url,
        logoUrl = dto.logo.ifBlank { null },
    )
}
