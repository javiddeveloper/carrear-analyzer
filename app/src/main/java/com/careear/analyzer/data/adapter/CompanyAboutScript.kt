package com.careear.analyzer.data.adapter

/**
 * Wraps a site's detail script so its result also carries `about`: what any ad page tells about the
 * company in the ways most sites share (the ad's structured data, a link labelled as the website).
 * What the site's own script found wins over these guesses.
 */
fun withCompanyAbout(detailScript: String): String = """
(function () {
  var r;
  try { r = JSON.parse($detailScript); } catch (e) { return $detailScript; }
  if (!r || r.challenge || r.pending) return JSON.stringify(r);
  var g = {};
  try {
    var host = location.hostname.replace(/^www\./, '');
    function external(h) { return h && /^https?:/.test(h) && h.indexOf(host) < 0; }
    document.querySelectorAll('script[type="application/ld+json"]').forEach(function (s) {
      try {
        var j = JSON.parse(s.textContent);
        if (j['@type'] !== 'JobPosting') return;
        var org = j.hiringOrganization || {};
        var site = org.sameAs || org.url || '';
        if (site && !/^https?:/.test(site)) site = 'https://' + site;
        if (external(site)) g.website = site;
        var addr = ((j.jobLocation || {}).address) || {};
        if (addr.streetAddress) g.address = [addr.addressRegion, addr.addressLocality, addr.streetAddress].filter(Boolean).join('، ');
        if (j.industry) g.industry = j.industry;
      } catch (e) {}
    });
    if (!g.website) document.querySelectorAll('a[href]').forEach(function (a) {
      if (!g.website && /وب.?سایت|website/i.test(a.textContent) && external(a.href)) g.website = a.href;
    });
  } catch (e) {}
  var own = r.about || {};
  Object.keys(own).forEach(function (k) { if (own[k]) g[k] = own[k]; });
  r.about = g;
  return JSON.stringify(r);
})()
"""
