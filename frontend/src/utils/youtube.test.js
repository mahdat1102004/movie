import { describe, expect, it } from 'vitest';
import { youtubeEmbed, youtubeId } from './youtube';

describe('youtube', () => {
  it.each([
    ['https://www.youtube.com/watch?v=aqz-KE-bpKQ', 'aqz-KE-bpKQ'],
    ['https://youtu.be/aqz-KE-bpKQ', 'aqz-KE-bpKQ'],
    ['https://m.youtube.com/embed/aqz-KE-bpKQ', 'aqz-KE-bpKQ'],
    ['https://www.youtube.com/shorts/aqz-KE-bpKQ', 'aqz-KE-bpKQ'],
  ])('lấy được mã video từ %s', (url, id) => {
    expect(youtubeId(url)).toBe(id);
  });

  it.each([null, '', 'khong-phai-url', 'https://evil.example/watch?v=aqz-KE-bpKQ', 'https://youtube.com/watch?v=<script>'])(
    'link lạ "%s" không nhúng', (url) => {
      expect(youtubeId(url)).toBeNull();
      expect(youtubeEmbed(url)).toBeNull();
    });

  it('link nhúng dùng youtube-nocookie', () => {
    expect(youtubeEmbed('https://youtu.be/aqz-KE-bpKQ')).toMatch(/^https:\/\/www\.youtube-nocookie\.com\/embed\/aqz-KE-bpKQ\?/);
  });
});
