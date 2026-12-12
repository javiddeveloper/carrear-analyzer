package com.careear.analyzer.data.freelance

/**
 * Page scripts for freelance sites. Each returns the shared detail shape plus `project`, read
 * from the page's visible text in its usual order (the class names are generated and change).
 */
object FreelanceScripts {
    private const val LINES = """
      function lines(root) { return (root.innerText || '').split('\n').map(function (l) { return l.trim(); }).filter(Boolean); }
      function idx(ls, re, from) { for (var i = from || 0; i < ls.length; i++) if (re.test(ls[i])) return i; return -1; }
      function num(s) { var t = (s || '').replace(/[۰-۹]/g, function (d) { return d.charCodeAt(0) - 0x06F0; }).replace(/[,٬]/g, ''); var m = t.match(/\d+(\.\d+)?/); return m ? parseFloat(m[0]) : null; }
    """

    val PONISHA_DETAIL = """
        (function () {
          $LINES
          var h1 = document.querySelector('h1');
          var main = document.querySelector('main');
          if (!h1 || !main) return JSON.stringify({ challenge: false, pending: true });
          var ls = lines(main);
          var p = { skills: [], competitors: [] };
          // Avatars by user name (their alt text): the original file, not Next's resized copy.
          var photos = {};
          main.ownerDocument.querySelectorAll('main img[alt]').forEach(function (im) {
            var s = im.getAttribute('src') || im.currentSrc || '';
            var m = s.match(/[?&]url=([^&]+)/);
            var u = m ? decodeURIComponent(m[1]) : s;
            if (u && u.indexOf('http') === 0 && im.alt) photos[im.alt.trim()] = u;
          });
          if (ls[0] && ls[0].length < 14) p.status = ls[0];
          var tl = idx(ls, /زمان باقی‌?مانده برای ارسال پیشنهاد/);
          if (tl > 0) { p.timeLeft = ls[tl - 1]; p.category = ls[tl - 2]; }
          var bi = idx(ls, /تومان/, Math.max(tl, 0));
          if (bi >= 0) p.budget = ls[bi];
          var si = idx(ls, /^مهارت‌?های مورد نیاز/);
          var se = idx(ls, /^سرویس‌?های مرتبط|^توضیحات بیشتر/, si + 1);
          var desc = ls.slice(bi + 1, si > 0 ? si : bi + 12).join('\n');
          if (si > 0) p.skills = ls.slice(si + 1, se > si ? se : si + 8);
          var ei = idx(ls, /کارفرما(ی)? این پروژه است/);
          if (ei >= 0) p.employer = ls[ei].replace(/\s*کارفرما(ی)? این پروژه است\.?/, '').trim();
          var a = main.querySelector('a[href^="/profile/"]');
          if (a) p.employerUrl = 'https://ponisha.ir' + a.getAttribute('href');
          if (p.employer && photos[p.employer]) p.employerPhoto = photos[p.employer];
          var ci = idx(ls, /پیشنهاد ارسال کرده‌?اند/);
          if (ci >= 0) {
            var end = idx(ls, /^موارد بیشتر|^آخرین پروژه/, ci + 1); if (end < 0) end = ls.length;
            for (var i = ci + 1; i < end; i++) {
              if (!/^زمان تحویل/.test(ls[i])) continue;
              var j = i - 1, rc = null, r = null;
              if (/امتیاز/.test(ls[j])) { rc = num(ls[j]); j--; }
              if (/^\d+(\.\d+)?$/.test(ls[j])) { r = parseFloat(ls[j]); j--; }
              p.competitors.push({ name: ls[j], rating: r, ratingCount: rc, days: num(ls[i]), ago: /پیش/.test(ls[i + 2] || '') ? ls[i + 2] : null,
                photo: photos[ls[j]] || null, profileUrl: 'https://ponisha.ir/profile/' + encodeURIComponent(ls[j]) });
            }
          }
          var facts = [];
          if (p.budget) facts.push({ label: 'بودجه', value: p.budget });
          if (p.timeLeft) facts.push({ label: 'مهلت پیشنهاد', value: p.timeLeft });
          if (p.category) facts.push({ label: 'دسته', value: p.category });
          if (p.status) facts.push({ label: 'وضعیت', value: p.status });
          return JSON.stringify({ challenge: false, title: h1.innerText.trim(), company: p.employer || '', logo: '', facts: facts,
            sections: desc ? [{ title: 'شرح پروژه', body: desc }] : [], project: p });
        })()
    """.trimIndent()

    val KARLANCER_DETAIL = """
        (function () {
          $LINES
          var h1 = [].slice.call(document.querySelectorAll('h1')).pop();
          if (!h1) return JSON.stringify({ challenge: false, pending: true });
          var ls = lines(document.querySelector('main') || document.body);
          var title = h1.innerText.trim();
          var s = idx(ls, /^بودجه$/);
          var p = { skills: [], competitors: [], status: 'باز' };
          if (s >= 0) {
            var parts = [];
            for (var i = s + 1; i < s + 6 && !/^زمان پیشنهادی/.test(ls[i]); i++) parts.push(ls[i]);
            p.budget = parts.join(' ');
          }
          var d = idx(ls, /^زمان پیشنهادی/, s);
          if (d >= 0) p.duration = ls[d + 1];
          var e = idx(ls, /^ثبت پیشنهاد روی پروژه/, d);
          if (d >= 0 && e > d) {
            var mid = ls.slice(d + 2, e);
            mid.forEach(function (l) { if (/کارفرما|امتیاز/.test(l)) p.employerNote = l; else if (l.length < 25) p.city = l; });
          }
          var end = idx(ls, /^مشاهده جزئیات پیشنهادها|^گزارش تخلف/, e);
          var body = ls.slice(e + 2, end > e ? end : e + 12);
          var desc = body.filter(function (l) { return l.length > 25 && !/^داشتن نمونه کار/.test(l); }).join('\n');
          p.skills = body.filter(function (l) { return l.length <= 25; }).slice(0, 10);
          var facts = [];
          if (p.budget) facts.push({ label: 'بودجه', value: p.budget });
          if (p.duration) facts.push({ label: 'زمان پیشنهادی کارفرما', value: p.duration });
          if (p.employerNote) facts.push({ label: 'کارفرما', value: p.employerNote });
          if (p.city) facts.push({ label: 'شهر', value: p.city });
          return JSON.stringify({ challenge: false, title: title, company: '', logo: '', facts: facts,
            sections: desc ? [{ title: 'شرح پروژه', body: desc }] : [], project: p });
        })()
    """.trimIndent()

    /**
     * Ponisha profile, read for the employer side only: the overall score freelancers gave them
     * as an employer, the per-criterion scores and their reviews. A profile also shows the person's
     * scores as a freelancer; those say nothing about how they pay, so they are left out.
     */
    val PONISHA_EMPLOYER = """
        (function () {
          $LINES
          var main = document.querySelector('main');
          var h = main && main.querySelector('h1, h2');
          if (!h) return JSON.stringify({ challenge: false, pending: true });
          var ls = lines(main);
          var o = { name: h.innerText.trim(), criteria: [], reviews: [], reviewCount: 0 };
          ls.forEach(function (l) {
            if (/^آخرین فعالیت/.test(l)) o.lastActive = l.replace('آخرین فعالیت', '').trim();
            if (/^عضو پونیشا از/.test(l)) o.memberSince = l.replace('عضو پونیشا از', '').trim();
            if (/پروژه (ایجاد|ثبت) شده/.test(l)) o.projects = l;
          });
          var si = idx(ls, /امتیاز کلی کارفرما/);
          if (si >= 0) {
            var stop = idx(ls, /امتیاز کلی فریلنسر/, si + 1); if (stop < 0) stop = ls.length;
            if (/^\d+(\.\d+)?$/.test(ls[si + 1])) o.score = num(ls[si + 1]);
            var rc = idx(ls, /از\s*\S+\s*نظر ثبت شده/, si);
            if (rc >= 0 && rc < stop) o.reviewCount = num(ls[rc]) || 0;
            var last = si;
            for (var i = si; i < stop; i++) {
              if (/^\d+(\.\d+)?\/5$/.test(ls[i]) && i > 0) { o.criteria.push({ first: ls[i - 1], second: num(ls[i]) }); last = i; }
            }
            var date = /\d+\s+(فروردین|اردیبهشت|خرداد|تیر|مرداد|شهریور|مهر|آبان|آذر|دی|بهمن|اسفند)\s+\d{4}/;
            var heads = [];
            for (var k = last + 1; k + 1 < stop; k++) if (date.test(ls[k + 1]) && !date.test(ls[k])) heads.push(k);
            heads.forEach(function (hd, n) {
              var end = n + 1 < heads.length ? heads[n + 1] : stop;
              var rest = ls.slice(hd + 3, end).filter(function (l) { return !/^[A-Z]{2}$/.test(l) && !/^\d+$/.test(l); });
              if (rest.length) o.reviews.push({ by: ls[hd], date: ls[hd + 1], project: ls[hd + 2], text: rest.join(' ') });
            });
            var f = idx(ls, /^پایان‌?یافته\s*\(/); if (f >= 0) o.finished = num(ls[f]);
            var g = idx(ls, /^درحال انجام\s*\(/); if (g >= 0) o.inProgress = num(ls[g]);
          }
          o.challenge = false;
          // The score block renders after the heading; wait for it (the loader gives up after its timeout).
          o.pending = si < 0;
          return JSON.stringify(o);
        })()
    """.trimIndent()
}
