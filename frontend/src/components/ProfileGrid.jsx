import React from 'react';
import ProfileCard from './ProfileCard';

export default function ProfileGrid({ profiles, onViewProfile, onSendInterest }) {
  if (!profiles || profiles.length === 0) return null;

  return (
    <section className="profile-grid-section" aria-label="Available Matrimonial Profiles">
      <div className="profile-grid-header">
        <span className="results-count">
          Showing <strong>{profiles.length}</strong> {profiles.length === 1 ? 'match' : 'matches'}
        </span>
      </div>

      <div className="profile-grid">
        {profiles.map((profile, index) => {
          // Use pk, UserSub or index for unique key
          const key = profile.UserSub || profile.pk || `profile-${index}`;
          return (
            <ProfileCard
              key={key}
              profile={profile}
              onViewProfile={onViewProfile}
              onSendInterest={onSendInterest}
            />
          );
        })}
      </div>
    </section>
  );
}
