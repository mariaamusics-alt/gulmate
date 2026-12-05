import React, { useState } from 'react';
import OtpVerification from './OtpVerification';
import {
  validateIndianMobile,
  validateOptionalEmail,
  calculateAgeFromDob,
  signUpWithMobile,
  confirmSignUp,
  resendConfirmationCode
} from '../api/authApi';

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

export default function SignUpFlow({ onSuccess, onSwitchToLogin }) {
  // Form input states
  const [fullName, setFullName] = useState('');
  const [phoneDigits, setPhoneDigits] = useState('');
  const [email, setEmail] = useState('');
  const [dob, setDob] = useState('');
  const [gender, setGender] = useState('BRIDE');
  const [religion, setReligion] = useState('HINDU');

  // Validation errors
  const [errors, setErrors] = useState({});
  const [generalError, setGeneralError] = useState(null);
  const [unconfirmedState, setUnconfirmedState] = useState(null);

  // Flow states: 'FORM' | 'OTP' | 'SUCCESS'
  const [step, setStep] = useState('FORM');
  const [isLoading, setIsLoading] = useState(false);
  const [otpMedium, setOtpMedium] = useState('SMS'); // 'SMS' or 'EMAIL'

  // Metadata from signup result
  const [registrationData, setRegistrationData] = useState(null);

  // Derived age state
  const ageValidation = calculateAgeFromDob(dob);
  const calculatedAge = ageValidation.isValid ? ageValidation.age : null;

  // Handle phone input formatting (strictly digits only, max 10 digits)
  const handlePhoneChange = (e) => {
    const rawVal = e.target.value.replace(/\D/g, '').slice(0, 10);
    setPhoneDigits(rawVal);

    if (errors.phone) {
      setErrors((prev) => ({ ...prev, phone: null }));
    }
    if (generalError) setGeneralError(null);
    if (unconfirmedState) setUnconfirmedState(null);
  };

  // Handle DOB input with auto-formatting slashes
  const handleDobChange = (e) => {
    let input = e.target.value.replace(/\D/g, '');
    if (input.length > 8) input = input.slice(0, 8);

    let formatted = '';
    if (input.length > 4) {
      formatted = `${input.slice(0, 2)}/${input.slice(2, 4)}/${input.slice(4)}`;
    } else if (input.length > 2) {
      formatted = `${input.slice(0, 2)}/${input.slice(2)}`;
    } else {
      formatted = input;
    }

    setDob(formatted);
    if (errors.dob) {
      setErrors((prev) => ({ ...prev, dob: null }));
    }
  };

  // Form submission handler
  const handleFormSubmit = async (e) => {
    e.preventDefault();
    setGeneralError(null);
    setUnconfirmedState(null);

    const newErrors = {};

    // 1. Full Name Validation
    if (!fullName.trim()) {
      newErrors.fullName = 'Please enter your full name.';
    }

    // 2. Mobile Number Validation
    const phoneCheck = validateIndianMobile(phoneDigits);
    if (!phoneCheck.isValid) {
      newErrors.phone = phoneCheck.error;
    }

    // 3. Optional Email Validation
    if (email.trim()) {
      const emailCheck = validateOptionalEmail(email);
      if (!emailCheck.isValid) {
        newErrors.email = emailCheck.error;
      }
    }

    // 4. DOB & Age Validation
    const dobCheck = calculateAgeFromDob(dob);
    if (!dobCheck.isValid) {
      newErrors.dob = dobCheck.error;
    } else if (dobCheck.error) {
      newErrors.dob = dobCheck.error; // e.g. age < 18
    }

    if (Object.keys(newErrors).length > 0) {
      setErrors(newErrors);
      return;
    }

    setIsLoading(true);

    try {
      const result = await signUpWithMobile({
        phoneNumber: phoneDigits,
        fullName,
        email: email.trim() || undefined,
        dob,
        age: dobCheck.age,
        gender,
        religion
      });

      setRegistrationData({
        username: result.username,
        destination: result.destination,
        deliveryMedium: result.deliveryMedium,
        email: result.email,
        phoneFormatted: phoneCheck.formatted
      });

      setOtpMedium('SMS');
      setStep('OTP');
    } catch (err) {
      if (err.code === 'UsernameExistsException') {
        // Handle unconfirmed existing user gracefully
        setUnconfirmedState({
          username: phoneCheck.e164,
          phoneFormatted: phoneCheck.formatted
        });
      } else {
        setGeneralError(err.message || 'Unable to create account. Please try again.');
      }
    } finally {
      setIsLoading(false);
    }
  };

  // Verify OTP submission
  const handleVerifyOtp = async (code) => {
    setIsLoading(true);
    setGeneralError(null);

    const targetUsername = registrationData?.username || unconfirmedState?.username;

    try {
      await confirmSignUp({
        username: targetUsername,
        confirmationCode: code
      });

      setStep('SUCCESS');
      if (onSuccess) {
        onSuccess({
          name: fullName,
          phone: phoneDigits,
          isVerified: true
        });
      }
    } catch (err) {
      setGeneralError(err.message || 'Verification failed. Please check the code and try again.');
    } finally {
      setIsLoading(false);
    }
  };

  // Resend OTP handler
  const handleResendOtp = async () => {
    const targetUsername = registrationData?.username || unconfirmedState?.username;
    if (!targetUsername) return;

    await resendConfirmationCode({ username: targetUsername });
  };

  // Switch to Email Verification Fallback
  const handleSwitchToEmail = async () => {
    if (!email.trim()) return;
    setOtpMedium('EMAIL');
    setGeneralError(null);
    try {
      await handleResendOtp();
    } catch (e) {
      // Ignore initial resend trigger error, UI updates to email view
    }
  };

  // Handle Continuing Unconfirmed Account Verification
  const handleProceedUnconfirmedVerification = async () => {
    if (!unconfirmedState) return;

    setIsLoading(true);
    setGeneralError(null);

    try {
      await resendConfirmationCode({ username: unconfirmedState.username });
      setRegistrationData({
        username: unconfirmedState.username,
        destination: unconfirmedState.phoneFormatted,
        deliveryMedium: 'SMS',
        email: email.trim() || null,
        phoneFormatted: unconfirmedState.phoneFormatted
      });
      setOtpMedium('SMS');
      setStep('OTP');
      setUnconfirmedState(null);
    } catch (err) {
      setGeneralError(err.message || 'Unable to resend OTP right now. Please try again.');
    } finally {
      setIsLoading(false);
    }
  };

  // Render OTP Verification View
  if (step === 'OTP') {
    return (
      <div className="auth-wrapper">
        <OtpVerification
          destination={
            otpMedium === 'EMAIL'
              ? (registrationData?.email || email)
              : (registrationData?.destination || registrationData?.phoneFormatted)
          }
          deliveryMedium={otpMedium}
          username={registrationData?.username}
          email={email.trim()}
          onVerify={handleVerifyOtp}
          onResend={handleResendOtp}
          onSwitchToEmail={email.trim() ? handleSwitchToEmail : null}
          isLoading={isLoading}
          error={generalError}
          onBack={() => {
            setStep('FORM');
            setGeneralError(null);
          }}
        />
      </div>
    );
  }

  // Render Registration Success View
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
          <h2 className="auth-title">Registration Verified!</h2>
          <p className="auth-subtitle">
            Welcome to Bandhan Matrimony, <strong>{fullName || 'Member'}</strong>. Your mobile number has been successfully verified.
          </p>
          <div className="success-actions">
            <button
              type="button"
              className="btn btn-primary btn-state-action"
              onClick={() => {
                if (onSwitchToLogin) onSwitchToLogin();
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

  // Render Sign-Up Form View
  return (
    <div className="auth-wrapper">
      <div className="auth-card" role="region" aria-label="Create Bandhan Matrimony Account">
        <div className="auth-card-header">
          <div className="auth-icon-bubble">
            <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#800020" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"></path>
              <circle cx="8.5" cy="7" r="4"></circle>
              <line x1="20" y1="8" x2="20" y2="14"></line>
              <line x1="23" y1="11" x2="17" y2="11"></line>
            </svg>
          </div>
          <h2 className="auth-title">Create Account</h2>
          <p className="auth-subtitle">Join thousands of verified members seeking their ideal life partner.</p>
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
                An account with mobile number <strong>{unconfirmedState.phoneFormatted}</strong> was created previously but has not been verified.
              </p>
              <button
                type="button"
                className="btn btn-primary btn-sm btn-resend-notice"
                onClick={handleProceedUnconfirmedVerification}
                disabled={isLoading}
              >
                {isLoading ? 'Sending OTP...' : 'Verify with OTP Now'}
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

        <form onSubmit={handleFormSubmit} className="auth-form" noValidate>
          {/* Full Name */}
          <div className="form-group">
            <label htmlFor="signup-name" className="form-label">
              Full Name <span className="req-star">*</span>
            </label>
            <input
              id="signup-name"
              type="text"
              className={`form-input ${errors.fullName ? 'input-error' : ''}`}
              placeholder="e.g. Rahul Sharma"
              value={fullName}
              onChange={(e) => {
                setFullName(e.target.value);
                if (errors.fullName) setErrors((prev) => ({ ...prev, fullName: null }));
              }}
              disabled={isLoading}
              autoComplete="name"
              required
            />
            {errors.fullName && <span className="field-error-text">{errors.fullName}</span>}
          </div>

          {/* Mobile Number (REQUIRED) */}
          <div className="form-group">
            <label htmlFor="signup-phone" className="form-label">
              Mobile Number <span className="req-star">*</span>
            </label>
            <div className={`phone-input-group ${errors.phone ? 'group-error' : ''}`}>
              <div className="country-prefix" aria-label="Country code: India (+91)">
                <span className="flag-icon" aria-hidden="true">🇮🇳</span>
                <span className="prefix-code">+91</span>
                <span className="prefix-divider" aria-hidden="true">|</span>
              </div>
              <input
                id="signup-phone"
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
            {errors.phone ? (
              <span className="field-error-text">{errors.phone}</span>
            ) : (
              <span className="field-hint-text">Must be a valid 10-digit Indian number (starts with 6, 7, 8, or 9).</span>
            )}
          </div>

          {/* Email (OPTIONAL) */}
          <div className="form-group">
            <div className="label-row">
              <label htmlFor="signup-email" className="form-label">
                Email <span className="optional-badge">(Optional)</span>
              </label>
            </div>
            <input
              id="signup-email"
              type="email"
              className={`form-input ${errors.email ? 'input-error' : ''}`}
              placeholder="name@example.com"
              value={email}
              onChange={(e) => {
                setEmail(e.target.value);
                if (errors.email) setErrors((prev) => ({ ...prev, email: null }));
              }}
              disabled={isLoading}
              autoComplete="email"
            />
            {errors.email ? (
              <span className="field-error-text">{errors.email}</span>
            ) : (
              <span className="field-hint-text">Used for backup verification and match alerts.</span>
            )}
          </div>

          {/* Profile For / Gender & Religion Row */}
          <div className="form-row-2col">
            <div className="form-group">
              <label htmlFor="signup-gender" className="form-label">
                Profile For <span className="req-star">*</span>
              </label>
              <div className="select-wrapper">
                <select
                  id="signup-gender"
                  className="form-select"
                  value={gender}
                  onChange={(e) => setGender(e.target.value)}
                  disabled={isLoading}
                >
                  <option value="BRIDE">Bride (Female)</option>
                  <option value="GROOM">Groom (Male)</option>
                </select>
              </div>
            </div>

            <div className="form-group">
              <label htmlFor="signup-religion" className="form-label">
                Religion <span className="req-star">*</span>
              </label>
              <div className="select-wrapper">
                <select
                  id="signup-religion"
                  className="form-select"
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
          </div>

          {/* Date of Birth & Calculated Age */}
          <div className="form-group">
            <label htmlFor="signup-dob" className="form-label">
              Date of Birth <span className="req-star">*</span>
            </label>
            <div className="dob-container">
              <input
                id="signup-dob"
                type="text"
                inputMode="numeric"
                maxLength={10}
                className={`form-input dob-input ${errors.dob ? 'input-error' : ''}`}
                placeholder="DD/MM/YYYY"
                value={dob}
                onChange={handleDobChange}
                disabled={isLoading}
                autoComplete="bday"
                required
              />
              {calculatedAge !== null && (
                <div className="calculated-age-badge" aria-live="polite">
                  <span className="age-label">Age:</span>
                  <strong className="age-value">{calculatedAge} years</strong>
                </div>
              )}
            </div>
            {errors.dob ? (
              <span className="field-error-text">{errors.dob}</span>
            ) : (
              <span className="field-hint-text">Enter as DD/MM/YYYY (e.g. 12/06/1999). Age calculates automatically.</span>
            )}
          </div>

          {/* Submit Action */}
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
                  <span>Sending Verification Code...</span>
                </>
              ) : (
                <>
                  <span>Continue & Send Mobile OTP</span>
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                    <line x1="5" y1="12" x2="19" y2="12"></line>
                    <polyline points="12 5 19 12 12 19"></polyline>
                  </svg>
                </>
              )}
            </button>
          </div>

          {/* Toggle to Login */}
          <div className="auth-card-footer">
            <p className="footer-text">
              Already have an account?{' '}
              <button
                type="button"
                className="btn-link"
                onClick={onSwitchToLogin}
                disabled={isLoading}
              >
                Log In with Mobile OTP
              </button>
            </p>
          </div>
        </form>
      </div>
    </div>
  );
}
