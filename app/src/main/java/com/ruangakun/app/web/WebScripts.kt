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

          // Download blob: dan data: tanpa batas ukuran, dikirim per
          // potongan kecil supaya file besar tidak ditahan semua di RAM.
          window.__ruangFetch = function (url, name) {
            var id = 'f' + Date.now() + Math.random().toString(36).slice(2);
            fetch(url).then(function (r) { return r.blob(); }).then(function (blob) {
              send({ type: 'file-start', id: id, name: name || 'download',
                     mime: blob.type, size: blob.size });
              var CHUNK = 512 * 1024, offset = 0;
              function next() {
                if (offset >= blob.size) { send({ type: 'file-end', id: id }); return; }
                var part = blob.slice(offset, offset + CHUNK);
                offset += part.size;
                var reader = new FileReader();
                reader.onload = function () {
                  send({ type: 'file-chunk', id: id,
                         data: String(reader.result).split(',')[1] || '' });
                  next();
                };
                reader.onerror = function () {
                  send({ type: 'file-abort', id: id, message: 'Gagal membaca file' });
                };
                reader.readAsDataURL(part);
              }
              next();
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
