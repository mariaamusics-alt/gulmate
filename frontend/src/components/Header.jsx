import React from 'react';

export default function Header({
  activeTab = 'discovery',
  onTabChange,
  currentUser = null,
  onLogout
}) {
  return (
    <header className="discovery-header">
      <div className="header-container">
        <div className="header-top-row">
          <div className="brand-badge" onClick={() => onTabChange && onTabChange('discovery')} role="button" tabIndex={0}>
            <div className="brand-symbol" aria-hidden="true">
              <svg width="24" height="24" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
                <path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z" fill="url(#goldGradient)"/>
                <defs>
                  <linearGradient id="goldGradient" x1="2" y1="3" x2="22" y2="21.35" gradientUnits="userSpaceOnUse">
                    <stop stopColor="#E5C158" />
                    <stop offset="1" stopColor="#B38728" />
                  </linearGradient>
                </defs>
              </svg>
            </div>
            <span className="brand-name">Bandhan Matrimony</span>
          </div>

          {/* Navigation Items */}
          <nav className="header-nav" aria-label="Main Navigation">
            <button
              type="button"
              className={`nav-item ${activeTab === 'discovery' ? 'active' : ''}`}
              onClick={() => onTabChange && onTabChange('discovery')}
            >
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <circle cx="11" cy="11" r="8"></circle>
                <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
              </svg>
              <span>Discover Profiles</span>
            </button>

            {currentUser ? (
              <div className="user-profile-menu">
                <span className="user-badge">
                  <span className="user-dot"></span>
                  {currentUser.name || currentUser.phone || 'Verified Member'}
                </span>
                <button
                  type="button"
                  className="btn-nav-logout"
                  onClick={onLogout}
                  title="Sign Out"
                >
                  Sign Out
                </button>
              </div>
            ) : (
              <>
                <button
                  type="button"
                  className={`nav-item ${activeTab === 'signup' ? 'active' : ''}`}
                  onClick={() => onTabChange && onTabChange('signup')}
                >
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"></path>
                    <circle cx="8.5" cy="7" r="4"></circle>
                    <line x1="20" y1="8" x2="20" y2="14"></line>
                    <line x1="23" y1="11" x2="17" y2="11"></line>
                  </svg>
                  <span>Create Account</span>
                </button>

                <button
                  type="button"
                  className={`nav-item btn-nav-login ${activeTab === 'login' ? 'active' : ''}`}
                  onClick={() => onTabChange && onTabChange('login')}
                >
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"></path>
                    <polyline points="10 17 15 12 10 7"></polyline>
                    <line x1="15" y1="12" x2="3" y2="12"></line>
                  </svg>
                  <span>Log In</span>
                </button>
              </>
            )}
          </nav>
        </div>

        {activeTab === 'discovery' && (
          <div className="header-hero">
            <h1 className="page-title">Discover Profiles</h1>
            <p className="page-subtitle">Find verified matrimonial profiles that match your preferences.</p>
          </div>
        )}
      </div>
    </header>
  );
}
