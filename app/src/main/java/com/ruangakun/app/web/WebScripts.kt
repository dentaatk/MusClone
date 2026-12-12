package com.ruangakun.app.web

/**
 * Script yang disuntikkan HANYA ke origin muse.ai. Deteksi tombol Stop dan
 * kolom ketik bersifat best-effort: struktur halaman bisa berubah.
 */
object WebScripts {
    const val BRIDGE = "RuangBridge"

    val DOCUMENT_START = """
        (function () {
          if (window.top !== window || window.__ruang) return;
          window.__ruang = true;
          function send(data) {
            try { window.RuangBridge.postMessage(JSON.stringify(data)); } catch (e) {}
          }

          // Enter = baris baru
          document.addEventListener('keydown', function (e) {
            if (e.key !== 'Enter' || e.isComposing || e.shiftKey || e.ctrlKey || e.metaKey || e.altKey) return;
            var el = e.target;
            if (!el) return;
            var area = el.tagName === 'TEXTAREA';
            if (!area && !el.isContentEditable) return;
            e.preventDefault();
            e.stopImmediatePropagation();
            if (area) document.execCommand('insertText', false, '\n');
            else document.execCommand('insertLineBreak');
          }, true);

          // Download blob: dan data:
          var MAX = 40 * 1024 * 1024;
          window.__ruangFetch = function (url, name) {
            fetch(url).then(function (r) { return r.blob(); }).then(function (blob) {
              if (blob.size > MAX) { send({ type: 'error', message: 'File lebih dari 40 MB' }); return; }
              var reader = new FileReader();
              reader.onload = function () {
                send({ type: 'file', name: name || 'download', mime: blob.type,
                       data: String(reader.result).split(',')[1] || '' });
              };
              reader.onerror = function () { send({ type: 'error', message: 'Gagal membaca file' }); };
              reader.readAsDataURL(blob);
            }).catch(function () { send({ type: 'error', message: 'Gagal mengambil file' }); });
          };
          document.addEventListener('click', function (e) {
            var a = e.target && e.target.closest ? e.target.closest('a[href]') : null;
            if (!a || !/^(blob|data):/.test(a.href)) return;
            e.preventDefault();
            e.stopImmediatePropagation();
            window.__ruangFetch(a.href, a.getAttribute('download'));
          }, true);

          // Jawaban selesai: tombol Stop pernah ada, lalu hilang 2x pengecekan
          var busy = false, gone = 0;
          setInterval(function () {
            var stop = document.querySelector(
              'button[aria-label*="stop" i], button[aria-label*="berhenti" i]');
            if (stop) {
              if (!busy) { busy = true; send({ type: 'busy' }); }
              gone = 0;
            } else if (busy && ++gone >= 2) {
              busy = false; gone = 0;
              send({ type: 'done' });
            }
          }, 1000);
        })();
    """.trimIndent()
}
