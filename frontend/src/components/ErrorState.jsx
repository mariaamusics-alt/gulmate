import React from 'react';

export default function ErrorState({ message = 'Unable to load profiles right now. Please try again.', onRetry }) {
  return (
    <div className="state-container error-state-container" role="alert">
      <div className="state-icon-bubble error-bubble">
        <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#D32F2F" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <circle cx="12" cy="12" r="10"></circle>
          <line x1="12" y1="8" x2="12" y2="12"></line>
          <line x1="12" y1="16" x2="12.01" y2="16"></line>
        </svg>
      </div>
      <h2 className="state-title">Something went wrong</h2>
      <p className="state-description">{message}</p>
      {onRetry && (
        <button
          type="button"
          className="btn btn-primary btn-state-action"
          onClick={onRetry}
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <polyline points="1 4 1 10 7 10"></polyline>
            <polyline points="23 20 23 14 17 14"></polyline>
            <path d="M20.49 9A9 9 0 0 0 5.64 5.64L1 10m22 4l-4.64 4.36A9 9 0 0 1 3.51 15"></path>
          </svg>
          <span>Retry</span>
        </button>
      )}
    </div>
  );
}
