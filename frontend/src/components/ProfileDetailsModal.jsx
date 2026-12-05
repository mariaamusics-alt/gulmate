import React, { useEffect } from 'react';

function getAvatarBgColor(name = '') {
  const colors = ['#800020', '#6b2d5c', '#2c5d63', '#7b3f00', '#1f4068', '#5c3d75', '#4a5859'];
  let hash = 0;
  for (let i = 0; i < name.length; i++) {
    hash = name.charCodeAt(i) + ((hash << 5) - hash);
  }
  return colors[Math.abs(hash) % colors.length];
}

function getInitials(name = '') {
  if (!name) return 'BM';
  const parts = name.trim().split(' ');
  if (parts.length >= 2) {
    return `${parts[0][0]}${parts[1][0]}`.toUpperCase();
  }
  return name.substring(0, 2).toUpperCase();
}

export default function ProfileDetailsModal({ profile, onClose, onSendInterest }) {
  // ESC key to close modal
  useEffect(() => {
    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    // Prevent background scrolling while modal is open
    document.body.style.overflow = 'hidden';

    return () => {
      window.removeEventListener('keydown', handleKeyDown);
      document.body.style.overflow = 'unset';
    };
  }, [onClose]);

  if (!profile) return null;

  const name = profile.Name || 'Member Profile';
  const age = profile.Age ? `${profile.Age} years` : 'Not specified';
  const gender = profile.Gender === 'BRIDE' ? 'Bride (Female)' : profile.Gender === 'GROOM' ? 'Groom (Male)' : (profile.Gender || 'Not specified');
  const religion = profile.Religion || 'Not specified';
  const city = profile.City || 'Not specified';
  const state = profile.State || '';
  const country = profile.Country || 'India';
  const locationSubtitle = [city, state, country].filter(s => Boolean(s) && s !== 'Not specified').join(', ') || country;
  const education = profile.Education || 'Not specified';
  const profession = profile.Profession || 'Not specified';
  const company = profile.Company || 'Private Sector';
  const annualIncome = profile.AnnualIncome || '';
  const maritalStatus = profile.MaritalStatus || 'Never Married';
  const bio = profile.Bio || 'Looking for a compatible life partner who values family, mutual respect, and companionship.';
  const photoUrl = profile.Photo1Key && profile.Photo1Key.startsWith('http') ? profile.Photo1Key : null;

  const initials = getInitials(name);
  const avatarBg = getAvatarBgColor(name);

  return (
    <div className="modal-backdrop" onClick={onClose} role="dialog" aria-modal="true" aria-labelledby="modal-profile-title">
      <div className="modal-container" onClick={(e) => e.stopPropagation()}>
        {/* Modal Close Button */}
        <button
          type="button"
          className="modal-close-btn"
          onClick={onClose}
          aria-label="Close profile details modal"
        >
          &times;
        </button>

        {/* Modal Header */}
        <div className="modal-hero">
          <div className="modal-avatar-wrapper">
            {photoUrl ? (
              <img
                src={photoUrl}
                alt={`${name}'s photo`}
                className="modal-photo"
                onError={(e) => {
                  e.target.style.display = 'none';
                  e.target.nextElementSibling.style.display = 'flex';
                }}
              />
            ) : null}
            <div
              className="modal-avatar-fallback"
              style={{
                display: photoUrl ? 'none' : 'flex',
                backgroundColor: avatarBg
              }}
              aria-hidden="true"
            >
              <span>{initials}</span>
            </div>
          </div>

          <div className="modal-hero-text">
            <div className="modal-hero-badges">
              <span className="badge badge-verified">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor">
                  <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/>
                </svg>
                Verified Profile
              </span>
              <span className="badge badge-gender">{gender}</span>
            </div>
            <h2 id="modal-profile-title" className="modal-profile-name">{name}</h2>
            <p className="modal-profile-subtitle">
              {age} • {religion} • {locationSubtitle}
            </p>
          </div>
        </div>

        {/* Modal Body / Information Sections */}
        <div className="modal-content">
          {/* About / Bio Section */}
          <section className="modal-section">
            <h3 className="section-title">
              <span className="section-icon">✍️</span> About Me
            </h3>
            <div className="bio-box">
              <p>{bio}</p>
            </div>
          </section>

          {/* Basic & Personal Details */}
          <section className="modal-section">
            <h3 className="section-title">
              <span className="section-icon">👤</span> Personal Details
            </h3>
            <div className="details-grid">
              <div className="detail-cell">
                <span className="cell-label">Age</span>
                <span className="cell-value">{age}</span>
              </div>
              <div className="detail-cell">
                <span className="cell-label">Gender</span>
                <span className="cell-value">{gender}</span>
              </div>
              <div className="detail-cell">
                <span className="cell-label">Religion</span>
                <span className="cell-value">{religion}</span>
              </div>
              <div className="detail-cell">
                <span className="cell-label">Marital Status</span>
                <span className="cell-value">{maritalStatus}</span>
              </div>
            </div>
          </section>

          {/* Location Details */}
          <section className="modal-section">
            <h3 className="section-title">
              <span className="section-icon">📍</span> Location
            </h3>
            <div className="details-grid">
              <div className="detail-cell">
                <span className="cell-label">City</span>
                <span className="cell-value">{city}</span>
              </div>
              {state && (
                <div className="detail-cell">
                  <span className="cell-label">State</span>
                  <span className="cell-value">{state}</span>
                </div>
              )}
              <div className="detail-cell">
                <span className="cell-label">Country</span>
                <span className="cell-value">{country}</span>
              </div>
            </div>
          </section>

          {/* Education & Career Details */}
          <section className="modal-section">
            <h3 className="section-title">
              <span className="section-icon">💼</span> Education & Career
            </h3>
            <div className="details-grid">
              <div className="detail-cell">
                <span className="cell-label">Highest Education</span>
                <span className="cell-value">{education}</span>
              </div>
              <div className="detail-cell">
                <span className="cell-label">Profession</span>
                <span className="cell-value">{profession}</span>
              </div>
              <div className="detail-cell">
                <span className="cell-label">Company / Workplace</span>
                <span className="cell-value">{company}</span>
              </div>
              {annualIncome && (
                <div className="detail-cell">
                  <span className="cell-label">Annual Income</span>
                  <span className="cell-value">{annualIncome}</span>
                </div>
              )}
            </div>
          </section>
        </div>

        {/* Modal Footer Actions */}
        <div className="modal-footer">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={onClose}
          >
            Close
          </button>
          <button
            type="button"
            className="btn btn-primary btn-modal-interest"
            onClick={() => {
              onSendInterest(profile);
            }}
          >
            <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
              <path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"/>
            </svg>
            <span>Express Interest</span>
          </button>
        </div>
      </div>
    </div>
  );
}
