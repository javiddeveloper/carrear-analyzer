package com.careear.analyzer.data.adapter.jobvision

import android.net.Uri
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.adapter.DtoJobSiteAdapter
import com.careear.analyzer.data.model.JobPosting
import org.json.JSONArray
import org.json.JSONObject

/**
 * Jobvision is an Angular app: the result cards (`<job-card>`) are rendered by JavaScript, so the
 * script reports `pending` until they (or a zero-results count) show up.
 */
class JobvisionAdapter : DtoJobSiteAdapter<JobvisionJobDto>() {
    override val site = JobSites.JOBVISION

    override fun searchUrl(query: String, page: Int): String =
        "https://jobvision.ir/jobs/keyword/${Uri.encode(query.trim())}?page=$page&sort=0" // sort=0: newest first

    override val extractionScript = """
        (function () {
          function txt(el) { return el ? el.textContent.replace(/\s+/g, ' ').trim() : ''; }
          function toLatin(s) {
            return s.replace(/[۰-۹]/g, function (d) { return d.charCodeAt(0) - 0x06F0; })
                    .replace(/[٠-٩]/g, function (d) { return d.charCodeAt(0) - 0x0660; });
          }
          var cards = document.querySelectorAll('job-card');
          var items = [], seen = {};
          for (var i = 0; i < cards.length; i++) {
            var c = cards[i];
            var a = c.querySelector('a[href^="/jobs/"]');
            var m = a && a.getAttribute('href').match(/^\/jobs\/(\d+)(\/[^?#]*)?/);
            if (!m || seen[m[1]]) continue;
            seen[m[1]] = true;
            var titleEl = c.querySelector('.job-card-title');
            var box = titleEl ? titleEl.parentElement : c;
            var details = [];
            var row = box.querySelector('div.jvt-text-sm');
            if (row) {
              for (var j = 0; j < row.children.length; j++) {
                var t = txt(row.children[j]).replace(/\s*،\s*/g, '، ');
                if (t && t !== '|') details.push(t);
              }
            }
            items.push({
              id: m[1],
              title: txt(titleEl) || a.getAttribute('aria-label') || '',
              company: txt(c.querySelector('a[href^="/companies/"]')),
              details: details,
              posted: txt(c.querySelector('span.jvt-text-gray-400')),
              urgent: !!c.querySelector('.urgent-tag'),
              path: m[0],
              logo: (c.querySelector('img') || {}).src || ''
            });
          }
          // Zero results: the heading shows a count of 0 and no cards render.
          var heading = txt(document.querySelector('h1, h2'));
          var count = parseInt(toLatin(heading).replace(/[,٬]/g, ''), 10);
          var pending = items.length === 0 && !(count === 0);
          var active = document.querySelector('pagination li.active');
          var next = active && active.nextElementSibling;
          var hasNext = !!(next && /pagination-page/.test(next.className));
          return JSON.stringify({ challenge: false, pending: pending, hasNext: hasNext, items: items });
        })()
    """.trimIndent()

    // Title is the first <h1>; every other h1/h2 heads a block whose text follows it.
    // Company and logo come from the page's schema.org JobPosting data.
    override val detailScript = """
        (function () {
          var h1 = document.querySelector('h1');
          if (!h1) return JSON.stringify({ challenge: false, pending: true });
          var ld = {};
          document.querySelectorAll('script[type="application/ld+json"]').forEach(function (s) {
            try { var j = JSON.parse(s.textContent); if (j['@type'] === 'JobPosting') ld = j; } catch (e) {}
          });
          var org = ld.hiringOrganization || {};
          var addr = ((ld.jobLocation || {}).address) || {};
          var facts = [];
          var loc = [addr.addressRegion, addr.addressLocality].filter(Boolean).join('، ');
          if (loc) facts.push({ label: 'محل کار', value: loc });
          var types = { 'full-time': 'تمام‌وقت', 'part-time': 'پاره‌وقت', 'contractor': 'قراردادی', 'intern': 'کارآموزی', 'remote': 'دورکاری' };
          if (ld.employmentType) facts.push({ label: 'نوع همکاری', value: types[ld.employmentType] || ld.employmentType });
          if (ld.industry) facts.push({ label: 'صنعت', value: ld.industry });
          var sections = [];
          document.querySelectorAll('h1, h2').forEach(function (h, i) {
            if (h === h1 || h.closest('footer')) return;
            var head = h.innerText.trim();
            var box = h.parentElement, n = 0;
            while (box && box.innerText.trim() === head && n++ < 5) box = box.parentElement;
            if (!box) return;
            var body = box.innerText.trim();
            if (body.indexOf(head) === 0) body = body.slice(head.length).trim();
            if (body) sections.push({ title: head, body: body });
          });
          // The page keeps the API's answer, company included, in Angular's saved state.
          var about = {};
          try {
            var st = JSON.parse((document.getElementById('ng-state') || {}).textContent || '{}');
            var co = null;
            (function find(o, depth) {
              if (co || !o || typeof o !== 'object' || depth > 6) return;
              if (o.company && typeof o.company === 'object' && o.company.name) { co = o.company; return; }
              Object.keys(o).forEach(function (k) { find(o[k], depth + 1); });
            })(st, 0);
            if (co) {
              var fa = function (x) { return x ? (x.titleFa || x.titleEn || '') : ''; };
              about.description = fa(co.description) || fa(co.shortDescription);
              if (co.website) about.website = /^https?:/.test(co.website) ? co.website : 'https://' + co.website;
              about.industry = (co.industries || []).map(fa).filter(Boolean).join('، ');
              about.size = fa(co.size);
              if (co.establishmentYear) about.founded = String(co.establishmentYear);
              if (co.companyLink) about.companyPage = 'https://jobvision.ir' + co.companyLink;
            }
          } catch (e) {}
          if (!about.website && org.sameAs) about.website = /^https?:/.test(org.sameAs) ? org.sameAs : 'https://' + org.sameAs;
          return JSON.stringify({
            challenge: false, pending: false,
            title: h1.innerText.trim(), company: org.name || '', logo: org.logo || '',
            facts: facts, sections: sections, about: about
          });
        })()
    """.trimIndent()

    override fun parse(rawJson: String): RawPage<JobvisionJobDto> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val details = o.optJSONArray("details") ?: JSONArray()
            JobvisionJobDto(
                id = o.getString("id"),
                title = o.getString("title"),
                company = o.optString("company"),
                details = (0 until details.length()).map(details::getString),
                posted = o.optString("posted"),
                urgent = o.optBoolean("urgent"),
                path = o.getString("path"),
                logo = o.optString("logo"),
            )
        }
        return RawPage(items, root.optBoolean("hasNext"))
    }

    override fun toDomain(dto: JobvisionJobDto) = JobPosting(
        siteId = site.id,
        id = dto.id,
        title = dto.title,
        company = dto.company.ifBlank { null },
        details = if (dto.urgent) listOf("فوری") + dto.details else dto.details,
        postedAgo = dto.posted.ifBlank { null },
        url = "https://jobvision.ir${dto.path}",
        logoUrl = dto.logo.ifBlank { null },
    )
}
