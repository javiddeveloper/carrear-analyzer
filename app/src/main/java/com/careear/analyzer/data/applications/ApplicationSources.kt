package com.careear.analyzer.data.applications

import com.careear.analyzer.data.JobSite
import com.careear.analyzer.data.JobSites
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads a site's «my applications» from inside its own page, signed in with the cookies or token
 * the in-app login left. The page script starts the requests once and reports `pending` until
 * they finish (the loader polls it), then returns `{state, items}`.
 */
interface ApplicationSource {
    val site: JobSite
    /** A page on the site that is loaded first, so the script runs signed in. */
    val pageUrl: String
    val script: String
    fun parse(item: JSONObject, order: Int): TrackedApplication?
}

/** Result of a source's script: the raw items, or why there are none. */
internal fun parseScriptResult(json: String, source: ApplicationSource): SiteResult {
    val obj = JSONObject(json)
    return when (obj.optString("state")) {
        "done" -> {
            val items = obj.optJSONArray("items") ?: JSONArray()
            SiteResult.Ok((0 until items.length()).mapNotNull { i -> source.parse(items.getJSONObject(i), i) })
        }
        "login" -> SiteResult.NeedsLogin
        // Still pending when the loader gave up: no token ever showed up means signed out; else just slow.
        else -> when {
            obj.optString("waiting") == "token" -> SiteResult.NeedsLogin
            obj.optBoolean("pending") -> SiteResult.Failed("${source.site.name} دیر جواب داد")
            else -> SiteResult.Failed(obj.optString("message").ifBlank { "پاسخ ${source.site.name} خوانده نشد" })
        }
    }
}

private fun JSONObject.str(name: String): String? = optString(name).takeIf { has(name) && !isNull(name) && it.isNotBlank() && it != "null" }

/** Jobinja's site API (`/api/v10/jobs/applied`), 25 per page, newest first; cookies sign it in. */
class JobinjaApplications : ApplicationSource {
    override val site = JobSites.JOBINJA
    override val pageUrl = "https://jobinja.ir/jobs/applied"
    override val script = """
        (function () {
          if (document.querySelector('#arvanRecaptcha, .redirect__captcha, #captcha_element')) return JSON.stringify({ challenge: true });
          if (!window.__careerApps) {
            window.__careerApps = { state: 'loading' };
            (async function () {
              try {
                // A signed-out visitor gets the login page (HTML) instead of JSON; a redirect alone means nothing.
                var get = async function (p) {
                  var r = await fetch('/api/v10/jobs/applied?page=' + p, { credentials: 'include', headers: { 'Accept': 'application/json', 'X-Requested-With': 'XMLHttpRequest' } });
                  if (r.status === 401 || r.status === 403) return null;
                  try { var j = await r.json(); return j.applications ? j : null; } catch (e) { return null; }
                };
                var first = await get(1);
                if (!first) { window.__careerApps = { state: 'login' }; return; }
                var pages = [first];
                var more = [];
                for (var p = 2; p <= Math.min($PAGES, first.applications.last_page); p++) more.push(get(p));
                (await Promise.all(more)).forEach(function (j) { if (j) pages.push(j); });
                var all = [];
                pages.forEach(function (j) {
                  j.applications.data.forEach(function (a) {
                    var c = (a.job && a.job.company) || {};
                    all.push({ id: a.short_id, title: a.job && a.job.title, company: c.persian_name || c.english_name,
                      logo: c.logo_templates && c.logo_templates.companies_logo_64x64, url: a.job_link,
                      status: a.status, machine: a.machine_status, applied: a.created_at });
                  });
                });
                window.__careerApps = { state: 'done', items: all };
              } catch (e) { window.__careerApps = { state: 'error', message: String(e) }; }
            })();
          }
          var s = window.__careerApps;
          if (s.state === 'loading') return JSON.stringify({ pending: true });
          return JSON.stringify(s);
        })();
    """.trimIndent()

    override fun parse(item: JSONObject, order: Int): TrackedApplication? {
        val id = item.str("id") ?: return null
        val machine = item.str("machine").orEmpty()
        return TrackedApplication(
            siteId = site.id, id = id,
            title = item.str("title").orEmpty(), company = item.str("company").orEmpty(),
            logoUrl = item.str("logo"), url = item.str("url"),
            stage = stageOf(machine), status = item.str("status").orEmpty(),
            appliedAt = item.str("applied"), order = order,
        )
    }

    internal companion object {
        /** The newest 75; older applications rarely change any more. */
        const val PAGES = 3

        fun stageOf(machine: String) = when {
            machine == "pending" -> Stage.Sent
            machine == "read" -> Stage.Seen
            machine.startsWith("interview") -> Stage.Interview
            machine == "hired" -> Stage.Hired
            machine.startsWith("dismissed") -> Stage.Rejected
            else -> Stage.Closed // expired, applicant_canceled
        }
    }
}

/**
 * Jobvision's candidate API; its bearer token is what the site's own page keeps in local storage
 * (and renews while the page is open), so the script waits for a fresh one.
 */
class JobvisionApplications : ApplicationSource {
    override val site = JobSites.JOBVISION
    override val pageUrl = "https://jobvision.ir/my-applications"
    override val script = """
        (function () {
          if (!window.__careerApps) {
            var raw = localStorage.getItem('CandidateClient_v2');
            var auth = null;
            try { auth = raw && JSON.parse(raw); } catch (e) {}
            var fresh = auth && auth.authzData && (!auth.access_token_expires_at || auth.access_token_expires_at > Date.now() + 30000);
            if (!fresh) return JSON.stringify({ pending: true, waiting: 'token' });
            window.__careerApps = { state: 'loading' };
            (async function () {
              try {
                var r = await fetch('https://candidateapi.jobvision.ir/api/v1/Application/GetListOfApplications', {
                  method: 'POST',
                  headers: { 'Authorization': 'Bearer ' + auth.authzData, 'Content-Type': 'application/json', 'Accept': 'application/json' },
                  body: JSON.stringify({ applicationStatus: 0, pageSize: $PAGE_SIZE, pageNumber: 1, jobFairId: null, sortType: 1 })
                });
                if (r.status === 401 || r.status === 403) { window.__careerApps = { state: 'login' }; return; }
                var j = await r.json();
                var list = (j.data && j.data.result) || [];
                window.__careerApps = { state: 'done', items: list.map(function (a) {
                  var p = a.jobPost || {}, c = p.company || {}, st = a.applicationStatus || {};
                  return { id: String(a.applicationId), title: p.title, company: c.nameFa || c.nameEn, logo: c.logoUrl,
                    url: p.id ? 'https://jobvision.ir/jobs/' + p.id : null, status: st.titleFa || st.title, statusId: st.id,
                    applied: a.applicationTime, seen: a.isSeen ? (a.firstSeenTimeByEmployer || 'دیده شده') : null };
                }) };
              } catch (e) { window.__careerApps = { state: 'error', message: String(e) }; }
            })();
          }
          var s = window.__careerApps;
          if (s.state === 'loading') return JSON.stringify({ pending: true });
          return JSON.stringify(s);
        })();
    """.trimIndent()

    override fun parse(item: JSONObject, order: Int): TrackedApplication? {
        val id = item.str("id") ?: return null
        val status = item.str("status").orEmpty()
        val seen = item.str("seen")
        return TrackedApplication(
            siteId = site.id, id = id,
            title = item.str("title").orEmpty(), company = item.str("company").orEmpty(),
            logoUrl = item.str("logo"), url = item.str("url"),
            stage = stageOf(status, seen != null), status = status,
            appliedAt = item.str("applied"), seenAt = seen, order = order,
        )
    }

    internal companion object {
        /** Active applications only; Jobvision files closed ads separately. */
        const val PAGE_SIZE = 50

        fun stageOf(status: String, seen: Boolean) = when {
            "رد" in status -> Stage.Rejected
            "انصراف" in status || "بسته" in status -> Stage.Closed
            "استخدام" in status -> Stage.Hired
            "نهایی" in status || "مصاحبه" in status -> Stage.Interview
            "ارزیابی" in status || seen -> Stage.Seen
            else -> Stage.Sent
        }
    }
}
