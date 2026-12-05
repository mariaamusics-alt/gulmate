import React from 'react';

export default function EmptyState({ onResetFilters }) {
  return (
    <div className="state-container empty-state-container" role="status">
      <div className="state-icon-bubble">
        <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#800020" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <circle cx="11" cy="11" r="8"></circle>
          <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
          <line x1="8" y1="11" x2="14" y2="11"></line>
        </svg>
      </div>
      <h2 className="state-title">No matching profiles found.</h2>
      <p className="state-description">
        Try changing your preferences and search again.
      </p>
      {onResetFilters && (
        <button
          type="button"
          className="btn btn-secondary btn-state-action"
          onClick={onResetFilters}
        >
          Reset Filters to Default
        </button>
      )}
    </div>
  );
}
