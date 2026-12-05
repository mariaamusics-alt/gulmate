import React from 'react';

const RELIGIONS = [
  { value: 'HINDU', label: 'Hindu' },
  { value: 'MUSLIM', label: 'Muslim' },
  { value: 'SIKH', label: 'Sikh' },
  { value: 'CHRISTIAN', label: 'Christian' },
  { value: 'JAIN', label: 'Jain' },
  { value: 'BUDDHIST', label: 'Buddhist' },
  { value: 'PARSI', label: 'Parsi' },
  { value: 'JEWISH', label: 'Jewish' },
  { value: 'SPIRITUAL', label: 'Spiritual' },
  { value: 'OTHER', label: 'Other' }
];

const GENDERS = [
  { value: 'BRIDE', label: 'Bride (Female)' },
  { value: 'GROOM', label: 'Groom (Male)' }
];

const LIMIT_OPTIONS = [5, 10, 20, 50];

export default function FilterBar({
  religion,
  setReligion,
  gender,
  setGender,
  limit,
  setLimit,
  onApply,
  isLoading
}) {
  const handleSubmit = (e) => {
    e.preventDefault();
    if (!isLoading) {
      onApply();
    }
  };

  return (
    <section className="filter-section" aria-label="Profile search filters">
      <form className="filter-card" onSubmit={handleSubmit}>
        <div className="filter-grid">
          {/* Religion Field */}
          <div className="filter-field">
            <label htmlFor="filter-religion" className="filter-label">
              <span className="label-icon">🕉️</span> Religion
            </label>
            <div className="select-wrapper">
              <select
                id="filter-religion"
                className="filter-select"
                value={religion}
                onChange={(e) => setReligion(e.target.value)}
                disabled={isLoading}
              >
                {RELIGIONS.map((rel) => (
                  <option key={rel.value} value={rel.value}>
                    {rel.label}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* Gender Field */}
          <div className="filter-field">
            <label htmlFor="filter-gender" className="filter-label">
              <span className="label-icon">👥</span> Looking For
            </label>
            <div className="select-wrapper">
              <select
                id="filter-gender"
                className="filter-select"
                value={gender}
                onChange={(e) => setGender(e.target.value)}
                disabled={isLoading}
              >
                {GENDERS.map((g) => (
                  <option key={g.value} value={g.value}>
                    {g.label}
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* Limit Field */}
          <div className="filter-field">
            <label htmlFor="filter-limit" className="filter-label">
              <span className="label-icon">🔢</span> Profiles Limit
            </label>
            <div className="select-wrapper">
              <select
                id="filter-limit"
                className="filter-select"
                value={limit}
                onChange={(e) => setLimit(Number(e.target.value))}
                disabled={isLoading}
              >
                {LIMIT_OPTIONS.map((opt) => (
                  <option key={opt} value={opt}>
                    {opt} Profiles
                  </option>
                ))}
              </select>
            </div>
          </div>

          {/* Action Button */}
          <div className="filter-actions">
            <button
              type="submit"
              className="btn btn-primary btn-apply"
              disabled={isLoading}
              aria-busy={isLoading}
            >
              {isLoading ? (
                <>
                  <span className="spinner-border" aria-hidden="true"></span>
                  <span>Searching...</span>
                </>
              ) : (
                <>
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <circle cx="11" cy="11" r="8"></circle>
                    <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
                  </svg>
                  <span>Apply Filters</span>
                </>
              )}
            </button>
          </div>
        </div>
      </form>
    </section>
  );
}
