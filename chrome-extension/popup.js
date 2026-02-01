// Popup script
const toggle = document.getElementById('toggle');
const statusText = document.getElementById('status-text');

// Get current status
chrome.runtime.sendMessage({ type: 'getStatus' }, (response) => {
  updateUI(response.enabled);
});

// Toggle click handler
toggle.addEventListener('click', () => {
  const isCurrentlyActive = toggle.classList.contains('active');
  const newState = !isCurrentlyActive;

  chrome.runtime.sendMessage({ type: 'setEnabled', enabled: newState }, () => {
    updateUI(newState);
  });
});

function updateUI(enabled) {
  if (enabled) {
    toggle.classList.add('active');
    statusText.textContent = 'Active';
    statusText.className = 'status-value active';
  } else {
    toggle.classList.remove('active');
    statusText.textContent = 'Disabled';
    statusText.className = 'status-value inactive';
  }
}
