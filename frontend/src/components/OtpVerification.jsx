import React, { useState, useEffect, useRef } from 'react';

export default function OtpVerification({
  destination = '',
  deliveryMedium = 'SMS',
  username,
  email,
  onVerify,
  onResend,
  onSwitchToEmail,
  isLoading = false,
  error = null,
  onBack
}) {
  const [digits, setDigits] = useState(['', '', '', '', '', '']);
  const [resendTimer, setResendTimer] = useState(60);
  const [canResend, setCanResend] = useState(false);
  const [resendStatus, setResendStatus] = useState('');
  const [isResending, setIsResending] = useState(false);

  const inputRefs = useRef([]);

  // Auto-focus the first input on mount
  useEffect(() => {
    if (inputRefs.current[0]) {
      inputRefs.current[0].focus();
    }
  }, []);

  // Countdown timer for resend OTP
  useEffect(() => {
    let timer = null;
    if (resendTimer > 0) {
      timer = setInterval(() => {
        setResendTimer((prev) => {
          if (prev <= 1) {
            setCanResend(true);
            return 0;
          }
          return prev - 1;
        });
      }, 1000);
    } else {
      setCanResend(true);
    }

    return () => {
      if (timer) clearInterval(timer);
    };
  }, [resendTimer]);

  const handleDigitChange = (index, value) => {
    // Only accept numeric digit
    const cleanVal = value.replace(/\D/g, '');
    
    // If user typed or pasted more than 1 char directly
    if (cleanVal.length > 1) {
      handlePasteString(cleanVal);
      return;
    }

    const newDigits = [...digits];
    newDigits[index] = cleanVal;
    setDigits(newDigits);

    // Auto-advance to next input if digit entered
    if (cleanVal && index < 5 && inputRefs.current[index + 1]) {
      inputRefs.current[index + 1].focus();
    }
  };

  const handleKeyDown = (index, e) => {
    // Backspace handling to go back to previous input
    if (e.key === 'Backspace' && !digits[index] && index > 0 && inputRefs.current[index - 1]) {
      inputRefs.current[index - 1].focus();
    }
    // Left arrow
    if (e.key === 'ArrowLeft' && index > 0 && inputRefs.current[index - 1]) {
      inputRefs.current[index - 1].focus();
    }
    // Right arrow
    if (e.key === 'ArrowRight' && index < 5 && inputRefs.current[index + 1]) {
      inputRefs.current[index + 1].focus();
    }
  };

  const handlePasteString = (pastedText) => {
    const numericChars = pastedText.replace(/\D/g, '').slice(0, 6);
    if (!numericChars) return;

    const newDigits = ['', '', '', '', '', ''];
    for (let i = 0; i < numericChars.length; i++) {
      newDigits[i] = numericChars[i];
    }
    setDigits(newDigits);

    // Focus either the next empty box or the 6th box
    const nextIndex = Math.min(numericChars.length, 5);
    if (inputRefs.current[nextIndex]) {
      inputRefs.current[nextIndex].focus();
    }
  };

  const handlePaste = (e) => {
    e.preventDefault();
    const pasted = e.clipboardData.getData('text');
    handlePasteString(pasted);
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    const otpCode = digits.join('');
    if (otpCode.length === 6 && !isLoading) {
      onVerify(otpCode);
    }
  };

  const handleResendClick = async () => {
    if (!canResend || isResending) return;

    setIsResending(true);
    setResendStatus('');
    try {
      if (onResend) {
        await onResend();
      }
      setResendStatus('A new verification code has been sent.');
      setResendTimer(60);
      setCanResend(false);
      setDigits(['', '', '', '', '', '']);
      if (inputRefs.current[0]) {
        inputRefs.current[0].focus();
      }
    } catch (err) {
      setResendStatus(err.message || 'Failed to resend code. Please try again.');
    } finally {
      setIsResending(false);
    }
  };

  const isComplete = digits.join('').length === 6;

  // Format destination display
  const displayTarget = destination || username || 'your registered mobile number';

  return (
    <div className="auth-card otp-card" role="region" aria-label="OTP Verification">
      <div className="auth-card-header">
        <div className="auth-icon-bubble">
          <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#800020" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <rect x="3" y="11" width="18" height="11" rx="2" ry="2"></rect>
            <path d="M7 11V7a5 5 0 0 1 10 0v4"></path>
          </svg>
        </div>
        <h2 className="auth-title">Verify {deliveryMedium === 'EMAIL' ? 'Email Address' : 'Mobile Number'}</h2>
        <p className="auth-subtitle">
          Enter the OTP sent to <strong className="highlight-destination">{displayTarget}</strong>
        </p>
      </div>

      <form onSubmit={handleSubmit} className="otp-form">
        {/* 6-box OTP Input */}
        <div className="otp-inputs-row" onPaste={handlePaste} role="group" aria-label="6 digit verification code">
          {digits.map((digit, idx) => (
            <input
              key={idx}
              ref={(el) => (inputRefs.current[idx] = el)}
              type="text"
              inputMode="numeric"
              pattern="[0-9]*"
              maxLength={1}
              value={digit}
              onChange={(e) => handleDigitChange(idx, e.target.value)}
              onKeyDown={(e) => handleKeyDown(idx, e)}
              className={`otp-digit-box ${digit ? 'filled' : ''} ${error ? 'error' : ''}`}
              aria-label={`Digit ${idx + 1} of 6`}
              disabled={isLoading}
              autoComplete="one-time-code"
            />
          ))}
        </div>

        {/* Error Message */}
        {error && (
          <div className="auth-error-banner" role="alert">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <circle cx="12" cy="12" r="10"></circle>
              <line x1="12" y1="8" x2="12" y2="12"></line>
              <line x1="12" y1="16" x2="12.01" y2="16"></line>
            </svg>
            <span>{error}</span>
          </div>
        )}

        {/* Resend Status Banner */}
        {resendStatus && (
          <div className="auth-info-banner" role="status">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" aria-hidden="true">
              <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path>
              <polyline points="22 4 12 14.01 9 11.01"></polyline>
            </svg>
            <span>{resendStatus}</span>
          </div>
        )}

        {/* Action Button */}
        <button
          type="submit"
          className="btn btn-primary btn-auth-submit"
          disabled={!isComplete || isLoading}
          aria-busy={isLoading}
        >
          {isLoading ? (
            <>
              <span className="spinner-border" aria-hidden="true"></span>
              <span>Verifying Code...</span>
            </>
          ) : (
            <>
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <polyline points="20 6 9 17 4 12"></polyline>
              </svg>
              <span>Verify & Proceed</span>
            </>
          )}
        </button>

        {/* Resend OTP Section with Countdown */}
        <div className="otp-resend-row">
          <p className="resend-text">
            Didn't receive the OTP?{' '}
            {canResend ? (
              <button
                type="button"
                className="btn-link resend-btn"
                onClick={handleResendClick}
                disabled={isResending}
              >
                {isResending ? 'Resending...' : 'Resend OTP'}
              </button>
            ) : (
              <span className="countdown-timer">
                Resend in <strong>{resendTimer}s</strong>
              </span>
            )}
          </p>
        </div>

        {/* Optional Email Fallback Verification Action */}
        {email && deliveryMedium !== 'EMAIL' && onSwitchToEmail && (
          <div className="otp-fallback-container">
            <div className="divider-line">
              <span>OR</span>
            </div>
            <button
              type="button"
              className="btn btn-secondary btn-fallback"
              onClick={onSwitchToEmail}
              disabled={isLoading}
            >
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"></path>
                <polyline points="22,6 12,13 2,6"></polyline>
              </svg>
              <span>Verify with Email Instead</span>
            </button>
          </div>
        )}

        {/* Back / Change Number Option */}
        {onBack && (
          <div className="auth-card-footer">
            <button
              type="button"
              className="btn-link btn-back"
              onClick={onBack}
              disabled={isLoading}
            >
              ← Edit details / Change number
            </button>
          </div>
        )}
      </form>
    </div>
  );
}
