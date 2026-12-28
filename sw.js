/* 전주 예수병원 배차 앱 설치용 (내용은 저장하지 않고 매번 새로 불러옵니다) */
self.addEventListener('install', function () { self.skipWaiting(); });
self.addEventListener('activate', function (e) { e.waitUntil(self.clients.claim()); });
self.addEventListener('fetch', function (e) { if (new URL(e.request.url).origin === self.location.origin) { e.respondWith(fetch(e.request)); } });
