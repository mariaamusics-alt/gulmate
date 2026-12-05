import React, { useState, useEffect, useCallback, useRef } from 'react';
import Header from './components/Header';
import FilterBar from './components/FilterBar';
import ProfileGrid from './components/ProfileGrid';
import ProfileDetailsModal from './components/ProfileDetailsModal';
import LoadingSkeleton from './components/LoadingSkeleton';
import EmptyState from './components/EmptyState';
import ErrorState from './components/ErrorState';
import Toast from './components/Toast';
import SignUpFlow from './components/SignUpFlow';
import LoginFlow from './components/LoginFlow';
import { fetchDiscoveryProfiles } from './api/discoveryApi';
import './styles/Discovery.css';

export default function App() {
  // Navigation & View State: 'discovery' | 'signup' | 'login'
  const [activeTab, setActiveTab] = useState('discovery');
  const [currentUser, setCurrentUser] = useState(null);

  // Filter States (defaults specified in user requirements)
  const [religion, setReligion] = useState('HINDU');
  const [gender, setGender] = useState('BRIDE');
  const [limit, setLimit] = useState(5);

  // Discovery Data & UI States
  const [profiles, setProfiles] = useState([]);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState(null);
  const [hasSearched, setHasSearched] = useState(false);
  const [lastEvaluatedKey, setLastEvaluatedKey] = useState(null);

  // Modal & Toast States
  const [selectedProfile, setSelectedProfile] = useState(null);
  const [toastMessage, setToastMessage] = useState('');

  // AbortController ref to cancel obsolete requests
  const abortControllerRef = useRef(null);

  /**
   * Main function to fetch candidate profiles
   */
  const loadProfiles = useCallback(async (currentReligion, currentGender, currentLimit) => {
    // Cancel previous in-flight request if still running
    if (abortControllerRef.current) {
      abortControllerRef.current.abort();
    }
    const controller = new AbortController();
    abortControllerRef.current = controller;

    setIsLoading(true);
    setError(null);

    try {
      const result = await fetchDiscoveryProfiles(
        {
          religion: currentReligion,
          gender: currentGender,
          limit: currentLimit
        },
        controller.signal
      );

      setProfiles(result.profiles);
      setLastEvaluatedKey(result.lastEvaluatedKey);
      setHasSearched(true);
    } catch (err) {
      if (err.name !== 'AbortError') {
        setError(err.message || 'Unable to load profiles right now. Please try again.');
        setProfiles([]);
      }
    } finally {
      setIsLoading(false);
    }
  }, []);

  // Initial load on mount with default filters
  useEffect(() => {
    loadProfiles(religion, gender, limit);

    return () => {
      if (abortControllerRef.current) {
        abortControllerRef.current.abort();
      }
    };
  }, [loadProfiles]);

  // Handler when user submits the filter form
  const handleApplyFilters = () => {
    loadProfiles(religion, gender, limit);
  };

  // Handler for retry on error
  const handleRetry = () => {
    loadProfiles(religion, gender, limit);
  };

  // Reset filters to defaults
  const handleResetFilters = () => {
    setReligion('HINDU');
    setGender('BRIDE');
    setLimit(5);
    loadProfiles('HINDU', 'BRIDE', 5);
  };

  // Profile Action: View Details Modal
  const handleViewProfile = (profile) => {
    setSelectedProfile(profile);
  };

  // Profile Action: Send Interest UI notification
  const handleSendInterest = (profile) => {
    setToastMessage('Interest feature will be connected soon.');
  };

  // Auth Success Handler
  const handleAuthSuccess = (userData) => {
    setCurrentUser(userData);
    setToastMessage(`Welcome ${userData.name || 'Member'}! You are now logged in.`);
    setActiveTab('discovery');
  };

  // Logout Handler
  const handleLogout = () => {
    setCurrentUser(null);
    setToastMessage('You have been signed out.');
  };

  return (
    <div className="discovery-app">
      {/* Top Branding & Navigation Header */}
      <Header
        activeTab={activeTab}
        onTabChange={setActiveTab}
        currentUser={currentUser}
        onLogout={handleLogout}
      />

      <main className="main-content">
        <div className="container">
          {/* 1. DISCOVERY VIEW */}
          {activeTab === 'discovery' && (
            <>
              {/* Discovery Filter Controls */}
              <FilterBar
                religion={religion}
                setReligion={setReligion}
                gender={gender}
                setGender={setGender}
                limit={limit}
                setLimit={setLimit}
                onApply={handleApplyFilters}
                isLoading={isLoading}
              />

              {/* Results Area */}
              <div className="results-container">
                {/* Loading State: Shimmer skeleton cards */}
                {isLoading && <LoadingSkeleton count={limit > 6 ? 6 : limit} />}

                {/* Error State: Friendly message & retry */}
                {!isLoading && error && (
                  <ErrorState message={error} onRetry={handleRetry} />
                )}

                {/* Empty State: No matches found */}
                {!isLoading && !error && hasSearched && profiles.length === 0 && (
                  <EmptyState onResetFilters={handleResetFilters} />
                )}

                {/* Success State: Profile Grid */}
                {!isLoading && !error && profiles.length > 0 && (
                  <ProfileGrid
                    profiles={profiles}
                    onViewProfile={handleViewProfile}
                    onSendInterest={handleSendInterest}
                  />
                )}
              </div>
            </>
          )}

          {/* 2. SIGN UP / CREATE ACCOUNT VIEW */}
          {activeTab === 'signup' && (
            <SignUpFlow
              onSuccess={handleAuthSuccess}
              onSwitchToLogin={() => setActiveTab('login')}
            />
          )}

          {/* 3. LOGIN VIEW */}
          {activeTab === 'login' && (
            <LoginFlow
              onSuccess={handleAuthSuccess}
              onSwitchToSignUp={() => setActiveTab('signup')}
            />
          )}
        </div>
      </main>

      {/* Profile Details Modal */}
      {selectedProfile && (
        <ProfileDetailsModal
          profile={selectedProfile}
          onClose={() => setSelectedProfile(null)}
          onSendInterest={handleSendInterest}
        />
      )}

      {/* Toast Feedback Notification */}
      <Toast
        message={toastMessage}
        onClose={() => setToastMessage('')}
      />

      {/* Footer */}
      <footer className="discovery-footer">
        <div className="container">
          <p>© {new Date().getFullYear()} Bandhan Matrimony. Pure Matchmaking & Verified Profiles.</p>
        </div>
      </footer>
    </div>
  );
}
