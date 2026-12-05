import React from 'react';

// Generates soft, pleasing initials background color based on name
function getAvatarBgColor(name = '') {
  const colors = [
    '#800020', // Burgundy
    '#6b2d5c', // Plum
    '#2c5d63', // Deep teal
    '#7b3f00', // Cinnamon
    '#1f4068', // Royal Navy
    '#5c3d75', // Purple
    '#4a5859'  // Slate
  ];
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

export default function ProfileCard({ profile, onViewProfile, onSendInterest }) {
  if (!profile) return null;

  // Extract clean display fields (Strictly omitting internal backend fields)
  const name = profile.Name || 'Member Profile';
  const age = profile.Age ? `${profile.Age} years` : '';
  const gender = profile.Gender === 'BRIDE' ? 'Bride' : profile.Gender === 'GROOM' ? 'Groom' : (profile.Gender || '');
  const religion = profile.Religion || '';
  const city = profile.City || '';
  const state = profile.State || '';
  const country = profile.Country || '';
  const location = [city, state, country].filter(Boolean).join(', ');
  const education = profile.Education || '';
  const profession = profile.Profession || '';
  const company = profile.Company || '';
  const maritalStatus = profile.MaritalStatus || '';
  const bio = profile.Bio || '';
  const photoUrl = profile.Photo1Key && profile.Photo1Key.startsWith('http') ? profile.Photo1Key : null;

  const initials = getInitials(name);
  const avatarBg = getAvatarBgColor(name);

  return (
    <article className="profile-card" aria-label={`Matrimonial profile of ${name}`}>
      {/* Card Header & Photo/Avatar */}
      <div className="card-media-wrapper">
        {photoUrl ? (
          <img
            src={photoUrl}
            alt={`${name}'s photo`}
            className="profile-photo"
            loading="lazy"
            onError={(e) => {
              // Graceful fallback to avatar if photo fails to load
              e.target.style.display = 'none';
              e.target.nextElementSibling.style.display = 'flex';
            }}
          />
        ) : null}

        <div
          className="profile-avatar-fallback"
          style={{
            display: photoUrl ? 'none' : 'flex',
            backgroundColor: avatarBg
          }}
          aria-hidden="true"
        >
          <span className="avatar-initials">{initials}</span>
        </div>

        {gender && (
          <div className="gender-badge">
            <span>{gender}</span>
          </div>
        )}
      </div>

      {/* Card Content */}
      <div className="card-body">
        <div className="card-header-row">
          <h2 className="profile-name">{name}</h2>
          {age && <span className="profile-age-badge">{age}</span>}
        </div>

        {/* Quick Attribute Chips */}
        <div className="attribute-chips">
          {religion && (
            <span className="chip chip-religion">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <circle cx="12" cy="12" r="10"></circle>
                <path d="M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20"></path>
                <path d="M2 12h20"></path>
              </svg>
              {religion}
            </span>
          )}

          {location && (
            <span className="chip chip-location">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <path d="M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z"></path>
                <circle cx="12" cy="10" r="3"></circle>
              </svg>
              {location}
            </span>
          )}

          {maritalStatus && (
            <span className="chip chip-status">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"></path>
              </svg>
              {maritalStatus}
            </span>
          )}
        </div>

        {/* Career & Education Details */}
        <div className="profile-details-list">
          {profession && (
            <div className="detail-item">
              <span className="detail-icon" aria-hidden="true">💼</span>
              <span className="detail-text">
                <strong>{profession}</strong> {company ? `at ${company}` : ''}
              </span>
            </div>
          )}

          {education && (
            <div className="detail-item">
              <span className="detail-icon" aria-hidden="true">🎓</span>
              <span className="detail-text">{education}</span>
            </div>
          )}
        </div>

        {/* Short Bio */}
        {bio ? (
          <p className="profile-bio-preview">"{bio}"</p>
        ) : (
          <p className="profile-bio-empty">Looking for a caring, respectful partner to share a beautiful life journey together.</p>
        )}
      </div>

      {/* Card Actions */}
      <div className="card-footer">
        <button
          type="button"
          className="btn btn-secondary btn-view"
          onClick={() => onViewProfile(profile)}
          aria-label={`View full profile of ${name}`}
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z"></path>
            <circle cx="12" cy="12" r="3"></circle>
          </svg>
          <span>View Profile</span>
        </button>

        <button
          type="button"
          className="btn btn-primary btn-interest"
          onClick={() => onSendInterest(profile)}
          aria-label={`Send interest to ${name}`}
        >
          <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
            <path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"/>
          </svg>
          <span>Send Interest</span>
        </button>
      </div>
    </article>
  );
}
