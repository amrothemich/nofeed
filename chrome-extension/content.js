// Reddit Feed Blocker - Content Script
// Blocks feeds while allowing individual posts

function isAllowedUrl(url) {
  try {
    const urlObj = new URL(url);
    const hostname = urlObj.hostname;

    // Only check reddit URLs
    if (!hostname.includes('reddit.com')) {
      return true;
    }

    const path = urlObj.pathname;

    // Allow: Individual post pages (contain /comments/)
    if (path.includes('/comments/')) {
      return true;
    }

    // Allow: Media/static content
    if (hostname.startsWith('i.') || hostname.startsWith('v.') || hostname.startsWith('preview.')) {
      return true;
    }

    // Allow: API calls (for post content to load)
    if (path.startsWith('/api/') || path.startsWith('/svc/')) {
      return true;
    }

    // Allow: Login/account pages
    if (path.startsWith('/login') || path.startsWith('/register') || path.startsWith('/account')) {
      return true;
    }

    // Allow: Settings
    if (path.startsWith('/settings') || path.startsWith('/prefs')) {
      return true;
    }

    // Allow: Messages/notifications (direct messages, not feeds)
    if (path.startsWith('/message/')) {
      return true;
    }

    // Allow: Wiki pages
    if (path.includes('/wiki/')) {
      return true;
    }

    // Allow: About pages for subreddits
    if (path.includes('/about')) {
      return true;
    }

    // Block: Homepage
    if (path === '/' || path === '') {
      return false;
    }

    // Block: Popular and All feeds
    if (path === '/r/popular' || path.startsWith('/r/popular/') ||
        path === '/r/all' || path.startsWith('/r/all/')) {
      return false;
    }

    // Block: Search
    if (path.startsWith('/search')) {
      return false;
    }

    // Block: User profile feeds (but not specific content)
    if (path.match(/^\/user\/[^\/]+\/?$/) ||
        path.match(/^\/u\/[^\/]+\/?$/) ||
        path.match(/^\/user\/[^\/]+\/(posts|comments|submitted|gilded|overview)\/?/)) {
      return false;
    }

    // Block: Subreddit feeds
    // Pattern: /r/subredditname or /r/subredditname/ or /r/subredditname/hot|new|top|etc
    if (path.match(/^\/r\/[^\/]+\/?$/) ||
        path.match(/^\/r\/[^\/]+\/(hot|new|top|rising|controversial|best)\/?/)) {
      return false;
    }

    // Block: Multireddits
    if (path.match(/^\/r\/[^\/]+\+[^\/]+/)) {
      return false;
    }

    // Default: allow (to not break functionality)
    return true;
  } catch (e) {
    console.error('Reddit Feed Blocker: Error parsing URL', e);
    return true;
  }
}

function showBlockedPage() {
  // Stop the page from loading further
  window.stop();

  // Replace page content with blocked message
  document.documentElement.innerHTML = `
    <!DOCTYPE html>
    <html>
    <head>
      <title>Feed Blocked</title>
      <style>
        * {
          margin: 0;
          padding: 0;
          box-sizing: border-box;
        }
        body {
          font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, sans-serif;
          background: linear-gradient(135deg, #1a1a2e 0%, #16213e 100%);
          min-height: 100vh;
          display: flex;
          align-items: center;
          justify-content: center;
          color: #fff;
        }
        .container {
          text-align: center;
          padding: 40px;
          max-width: 500px;
        }
        .icon {
          font-size: 80px;
          margin-bottom: 20px;
        }
        h1 {
          font-size: 28px;
          margin-bottom: 16px;
          color: #ff6b6b;
        }
        p {
          font-size: 18px;
          color: #a0a0a0;
          line-height: 1.6;
          margin-bottom: 24px;
        }
        .tip {
          background: rgba(255, 255, 255, 0.1);
          border-radius: 12px;
          padding: 20px;
          margin-top: 20px;
        }
        .tip-title {
          font-size: 14px;
          color: #4ecdc4;
          text-transform: uppercase;
          letter-spacing: 1px;
          margin-bottom: 8px;
        }
        .tip-text {
          font-size: 14px;
          color: #ccc;
        }
        .url-display {
          background: rgba(0, 0, 0, 0.3);
          padding: 12px 20px;
          border-radius: 8px;
          font-family: monospace;
          font-size: 12px;
          color: #888;
          word-break: break-all;
          margin-top: 20px;
        }
      </style>
    </head>
    <body>
      <div class="container">
        <div class="icon">🚫</div>
        <h1>Feed Blocked</h1>
        <p>Reddit feeds are blocked to help you stay focused. You can still access individual posts directly.</p>
        <div class="tip">
          <div class="tip-title">How to access content</div>
          <div class="tip-text">You can visit individual posts by using direct links to specific Reddit posts (URLs containing /comments/).</div>
        </div>
        <div class="url-display">Blocked: ${window.location.href}</div>
      </div>
    </body>
    </html>
  `;
}

// Redirect posts to old.reddit.com to avoid the feed at the bottom
function redirectToOldReddit() {
  const url = window.location.href;
  if (url.includes('/comments/') &&
      !url.includes('old.reddit.com') &&
      url.includes('reddit.com')) {
    const oldUrl = url
      .replace('://www.reddit.com', '://old.reddit.com')
      .replace('://reddit.com', '://old.reddit.com');
    window.location.replace(oldUrl);
    return true;
  }
  return false;
}

// Check immediately when script runs
if (redirectToOldReddit()) {
  // Redirecting, don't do anything else
} else if (!isAllowedUrl(window.location.href)) {
  showBlockedPage();
}

// Also intercept navigation via History API (for SPA navigation)
const originalPushState = history.pushState;
const originalReplaceState = history.replaceState;

history.pushState = function(...args) {
  originalPushState.apply(this, args);
  if (!redirectToOldReddit() && !isAllowedUrl(window.location.href)) {
    showBlockedPage();
  }
};

history.replaceState = function(...args) {
  originalReplaceState.apply(this, args);
  if (!redirectToOldReddit() && !isAllowedUrl(window.location.href)) {
    showBlockedPage();
  }
};

// Listen for popstate (back/forward navigation)
window.addEventListener('popstate', () => {
  if (!redirectToOldReddit() && !isAllowedUrl(window.location.href)) {
    showBlockedPage();
  }
});

// Intercept link clicks
document.addEventListener('click', (e) => {
  const link = e.target.closest('a');
  if (link && link.href) {
    if (!isAllowedUrl(link.href)) {
      e.preventDefault();
      e.stopPropagation();
      showBlockedPage();
    }
  }
}, true);
