import React, { useState } from 'react';
import OtpVerification from './OtpVerification';
import {
  validateIndianMobile,
  initiateMobileLogin,
  verifyMobileLogin,
  resendConfirmationCode,
  confirmSignUp
} from '../api/authApi';

export default function LoginFlow({ onSuccess, onSwitchToSignUp }) {
  const [phoneDigits, setPhoneDigits] = useState('');
  const [phoneError, setPhoneError] = useState(null);
  const [generalError, setGeneralError] = useState(null);
  const [unconfirmedState, setUnconfirmedState] = useState(null);

  // States: 'PHONE' | 'OTP' | 'UNCONFIRMED_OTP' | 'SUCCESS'
  const [step, setStep] = useState('PHONE');
  const [isLoading, setIsLoading] = useState(false);
  const [sessionData, setSessionData] = useState(null);

  const handlePhoneChange = (e) => {
    const clean = e.target.value.replace(/\D/g, '').slice(0, 10);
    setPhoneDigits(clean);
    if (phoneError) setPhoneError(null);
    if (generalError) setGeneralError(null);
    if (unconfirmedState) setUnconfirmedState(null);
  };

  // 1. Initiate OTP login
  const handleSendOtp = async (e) => {
    e.preventDefault();
    setPhoneError(null);
    setGeneralError(null);
    setUnconfirmedState(null);

    const validation = validateIndianMobile(phoneDigits);
    if (!validation.isValid) {
      setPhoneError(validation.error);
      return;
    }

    setIsLoading(true);

    try {
      const result = await initiateMobileLogin({ phoneNumber: phoneDigits });
      setSessionData({
        username: result.username,
        session: result.session,
        phoneFormatted: validation.formatted
      });
      setStep('OTP');
    } catch (err) {
      if (err.code === 'UserNotConfirmedException' || err.message?.includes('not verified')) {
        setUnconfirmedState({
          username: validation.e164,
          phoneFormatted: validation.formatted
        });
      } else {
        setGeneralError(err.message || 'Failed to send OTP. Please try again.');
      }
    } finally {
      setIsLoading(false);
    }
  };

  // 2. Verify OTP login
  const handleVerifyLoginOtp = async (otpCode) => {
    setIsLoading(true);
    setGeneralError(null);

    try {
      if (step === 'UNCONFIRMED_OTP') {
        // Confirm unconfirmed signup code
        await confirmSignUp({
          username: unconfirmedState.username,
          confirmationCode: otpCode
        });
        setStep('SUCCESS');
        if (onSuccess) {
          onSuccess({
            phone: phoneDigits,
            isVerified: true
          });
        }
      } else {
        // Regular login OTP challenge response
        await verifyMobileLogin({
          username: sessionData.username,
          session: sessionData.session,
          otpCode: otpCode
        });
        setStep('SUCCESS');
        if (onSuccess) {
          onSuccess({
            phone: phoneDigits,
            isVerified: true
          });
        }
      }
    } catch (err) {
      setGeneralError(err.message || 'Invalid verification code. Please try again.');
    } finally {
      setIsLoading(false);
    }
  };

  // Resend OTP handler for login
  const handleResendLoginOtp = async () => {
    if (step === 'UNCONFIRMED_OTP' && unconfirmedState) {
      await resendConfirmationCode({ username: unconfirmedState.username });
    } else {
      const result = await initiateMobileLogin({ phoneNumber: phoneDigits });
      if (result.session) {
        setSessionData((prev) => ({ ...prev, session: result.session }));
      }
    }
  };

  // Handle Unconfirmed User Flow
  const handleProceedUnconfirmedVerification = async () => {
    if (!unconfirmedState) return;

    setIsLoading(true);
    setGeneralError(null);

    try {
      await resendConfirmationCode({ username: unconfirmedState.username });
      setStep('UNCONFIRMED_OTP');
    } catch (err) {
      setGeneralError(err.message || 'Unable to send OTP. Please try again.');
    } finally {
      setIsLoading(false);
    }
  };

  // Render OTP Screen
  if (step === 'OTP' || step === 'UNCONFIRMED_OTP') {
    const displayDestination = sessionData?.phoneFormatted || unconfirmedState?.phoneFormatted;
    const targetUsername = sessionData?.username || unconfirmedState?.username;

    return (
      <div className="auth-wrapper">
        <OtpVerification
          destination={displayDestination}
          deliveryMedium="SMS"
          username={targetUsername}
          onVerify={handleVerifyLoginOtp}
          onResend={handleResendLoginOtp}
          isLoading={isLoading}
          error={generalError}
          onBack={() => {
            setStep('PHONE');
            setGeneralError(null);
          }}
        />
      </div>
    );
  }

  // Render Login Success
  if (step === 'SUCCESS') {
    return (
      <div className="auth-wrapper">
        <div className="auth-card success-card" role="status">
          <div className="auth-icon-bubble success-bubble">
            <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#2E7D32" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path>
              <polyline points="22 4 12 14.01 9 11.01"></polyline>
            </svg>
          </div>
          <h2 className="auth-title">Welcome Back!</h2>
          <p className="auth-subtitle">
            You have successfully logged in to Bandhan Matrimony.
          </p>
          <div className="success-actions">
            <button
              type="button"
              className="btn btn-primary btn-state-action"
              onClick={() => {
                if (onSuccess) onSuccess({ phone: phoneDigits, isVerified: true });
                else window.location.reload();
              }}
            >
              Continue to Discover Profiles
            </button>
          </div>
        </div>
      </div>
    );
  }

  // Render Phone Entry Screen
  return (
    <div className="auth-wrapper">
      <div className="auth-card" role="region" aria-label="Bandhan Matrimony Login">
        <div className="auth-card-header">
          <div className="auth-icon-bubble">
            <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#800020" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4"></path>
              <polyline points="10 17 15 12 10 7"></polyline>
              <line x1="15" y1="12" x2="3" y2="12"></line>
            </svg>
          </div>
          <h2 className="auth-title">Log In with Mobile OTP</h2>
          <p className="auth-subtitle">
            Enter your registered Indian mobile number to receive a secure login OTP.
          </p>
        </div>

        {/* Existing Unconfirmed User Notice */}
        {unconfirmedState && (
          <div className="auth-notice-card" role="alert">
            <div className="notice-icon">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#E65100" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                <circle cx="12" cy="12" r="10"></circle>
                <line x1="12" y1="8" x2="12" y2="12"></line>
                <line x1="12" y1="16" x2="12.01" y2="16"></line>
              </svg>
            </div>
            <div className="notice-body">
              <h3 className="notice-title">Your account is not verified yet.</h3>
              <p className="notice-desc">
                Account with mobile <strong>{unconfirmedState.phoneFormatted}</strong> needs verification.
              </p>
              <button
                type="button"
                className="btn btn-primary btn-sm btn-resend-notice"
                onClick={handleProceedUnconfirmedVerification}
                disabled={isLoading}
              >
                {isLoading ? 'Sending OTP...' : 'Resend OTP & Verify'}
              </button>
            </div>
          </div>
        )}

        {/* General Error Banner */}
        {generalError && (
          <div className="auth-error-banner" role="alert">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <circle cx="12" cy="12" r="10"></circle>
              <line x1="12" y1="8" x2="12" y2="12"></line>
              <line x1="12" y1="16" x2="12.01" y2="16"></line>
            </svg>
            <span>{generalError}</span>
          </div>
        )}

        <form onSubmit={handleSendOtp} className="auth-form" noValidate>
          {/* Mobile Number Input with +91 Prefix */}
          <div className="form-group">
            <label htmlFor="login-phone" className="form-label">
              Mobile Number <span className="req-star">*</span>
            </label>
            <div className={`phone-input-group ${phoneError ? 'group-error' : ''}`}>
              <div className="country-prefix" aria-label="Country code: India (+91)">
                <span className="flag-icon" aria-hidden="true">🇮🇳</span>
                <span className="prefix-code">+91</span>
                <span className="prefix-divider" aria-hidden="true">|</span>
              </div>
              <input
                id="login-phone"
                type="tel"
                inputMode="numeric"
                pattern="[0-9]*"
                maxLength={10}
                className="form-input phone-number-input"
                placeholder="10-digit mobile number"
                value={phoneDigits}
                onChange={handlePhoneChange}
                disabled={isLoading}
                autoComplete="tel-national"
                required
              />
            </div>
            {phoneError ? (
              <span className="field-error-text">{phoneError}</span>
            ) : (
              <span className="field-hint-text">A 6-digit OTP will be sent to your mobile number via SMS.</span>
            )}
          </div>

          {/* Action Button */}
          <div className="form-submit-row">
            <button
              type="submit"
              className="btn btn-primary btn-auth-submit"
              disabled={isLoading}
              aria-busy={isLoading}
            >
              {isLoading ? (
                <>
                  <span className="spinner-border" aria-hidden="true"></span>
                  <span>Sending OTP...</span>
                </>
              ) : (
                <>
                  <span>Send OTP</span>
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <line x1="5" y1="12" x2="19" y2="12"></line>
                    <polyline points="12 5 19 12 12 19"></polyline>
                  </svg>
                </>
              )}
            </button>
          </div>

          {/* Toggle to Sign Up */}
          <div className="auth-card-footer">
            <p className="footer-text">
              Don't have an account?{' '}
              <button
                type="button"
                className="btn-link"
                onClick={onSwitchToSignUp}
                disabled={isLoading}
              >
                Create Account
              </button>
            </p>
          </div>
        </form>
      </div>
    </div>
  );
}
