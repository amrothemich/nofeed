// Reddit Feed Blocker - Background Service Worker

// Keep track of enabled state
let isEnabled = true;

// Load saved state
chrome.storage.sync.get(['enabled'], (result) => {
  isEnabled = result.enabled !== false; // Default to true
});

// Listen for messages from popup
chrome.runtime.onMessage.addListener((message, sender, sendResponse) => {
  if (message.type === 'getStatus') {
    sendResponse({ enabled: isEnabled });
  } else if (message.type === 'setEnabled') {
    isEnabled = message.enabled;
    chrome.storage.sync.set({ enabled: isEnabled });
    sendResponse({ success: true });
  }
  return true;
});

// Log when extension is installed
chrome.runtime.onInstalled.addListener(() => {
  console.log('Reddit Feed Blocker installed');
});
