import React from 'react';

export default function LoadingSkeleton({ count = 3 }) {
  const items = Array.from({ length: count });

  return (
    <div className="skeleton-grid" aria-label="Loading profiles" aria-busy="true">
      {items.map((_, i) => (
        <div key={i} className="skeleton-card">
          <div className="skeleton-media shimmer"></div>
          <div className="skeleton-body">
            <div className="skeleton-line shimmer title-line"></div>
            <div className="skeleton-chips">
              <div className="skeleton-chip shimmer"></div>
              <div className="skeleton-chip shimmer"></div>
            </div>
            <div className="skeleton-line shimmer detail-line"></div>
            <div className="skeleton-line shimmer detail-line short"></div>
            <div className="skeleton-line shimmer text-line"></div>
          </div>
          <div className="skeleton-footer">
            <div className="skeleton-btn shimmer"></div>
            <div className="skeleton-btn shimmer"></div>
          </div>
        </div>
      ))}
    </div>
  );
}
