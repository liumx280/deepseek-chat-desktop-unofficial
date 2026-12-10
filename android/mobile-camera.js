/* 手机版相机桥：WebView 对 <input capture> 支持不可靠，这里直接调原生相机 */
(function () {
  if (!window.DSPhoto || typeof window.DSPhoto.takePhoto !== 'function') return;
  var busy = false;
  function cameraButton(target) {
    var el = target;
    while (el && el.getAttribute) {
      if (el.getAttribute('data-ds-camera') !== null) return el;
      el = el.parentElement;
    }
    return null;
  }
  document.addEventListener('click', function (event) {
    var btn = cameraButton(event.target);
    if (!btn) return;
    event.preventDefault();
    event.stopPropagation();
    if (busy) return;
    busy = true;
    // 收起附件面板（点击被我们拦下了，React 的 onClick 不会执行）
    var mask = document.querySelector('.ds-sheet-mask');
    if (mask) mask.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    try { window.DSPhoto.takePhoto(); } catch (err) { busy = false; }
  }, true);
  window.__dsPhotoCb = function (dataUrl) {
    busy = false;
    if (!dataUrl) return;
    var input = document.querySelector('input[type=file][capture]');
    fetch(dataUrl).then(function (res) { return res.blob(); }).then(function (blob) {
      if (!input) return;
      var file = new File([blob], 'photo_' + Date.now() + '.jpg', { type: blob.type || 'image/jpeg' });
      var dt = new DataTransfer();
      dt.items.add(file);
      input.files = dt.files;
      input.dispatchEvent(new Event('change', { bubbles: true }));
    }).catch(function () {});
  };
})();
