/**
 * Bandhan Matrimony - Authentication Service (Frontend)
 * Real mobile OTP authentication will be integrated in Step 2.
 */

/**
 * Validates Indian mobile number format.
 * Returns normalized 10-digit string or throws error.
 * 
 * @param {string} phoneDigits - 10-digit phone number without prefix
 * @returns {{ isValid: boolean, error?: string, e164?: string, formatted?: string }}
 */
export function validateIndianMobile(phoneDigits) {
  const clean = (phoneDigits || '').replace(/\D/g, '');
  
  if (!clean) {
    return { isValid: false, error: 'Mobile number is required.' };
  }
  if (clean.length < 10) {
    return { isValid: false, error: 'Mobile number must be exactly 10 digits.' };
  }
  if (clean.length > 10) {
    return { isValid: false, error: 'Mobile number cannot exceed 10 digits.' };
  }
  if (!/^[6-9]/.test(clean)) {
    return { isValid: false, error: 'Indian mobile numbers must begin with 6, 7, 8, or 9.' };
  }

  const e164 = `+91${clean}`;
  const formatted = `+91 ${clean.substring(0, 5)} ${clean.substring(5, 10)}`;
  return { isValid: true, e164, formatted, clean };
}

/**
 * Validates email format (optional).
 * 
 * @param {string} email
 * @returns {{ isValid: boolean, error?: string }}
 */
export function validateOptionalEmail(email) {
  if (!email || !email.trim()) {
    return { isValid: true }; // Email is optional
  }
  const re = /^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;
  if (!re.test(email.trim())) {
    return { isValid: false, error: 'Please enter a valid email address.' };
  }
  return { isValid: true };
}

/**
 * Calculates exact age from DD/MM/YYYY format.
 * 
 * @param {string} dobString - Format DD/MM/YYYY
 * @returns {{ isValid: boolean, age?: number, error?: string }}
 */
export function calculateAgeFromDob(dobString) {
  if (!dobString || typeof dobString !== 'string') {
    return { isValid: false, error: 'Date of birth is required.' };
  }

  const parts = dobString.trim().split('/');
  if (parts.length !== 3) {
    return { isValid: false, error: 'Please enter Date of Birth as DD/MM/YYYY.' };
  }

  const day = parseInt(parts[0], 10);
  const month = parseInt(parts[1], 10);
  const year = parseInt(parts[2], 10);

  if (isNaN(day) || isNaN(month) || isNaN(year)) {
    return { isValid: false, error: 'Invalid date values in DD/MM/YYYY.' };
  }

  if (year < 1920 || year > new Date().getFullYear()) {
    return { isValid: false, error: 'Please enter a valid birth year.' };
  }

  if (month < 1 || month > 12) {
    return { isValid: false, error: 'Month must be between 01 and 12.' };
  }

  const daysInMonth = new Date(year, month, 0).getDate();
  if (day < 1 || day > daysInMonth) {
    return { isValid: false, error: `Day must be between 01 and ${daysInMonth} for month ${month}.` };
  }

  const today = new Date();
  const birthDate = new Date(year, month - 1, day);

  if (birthDate > today) {
    return { isValid: false, error: 'Date of birth cannot be in the future.' };
  }

  let age = today.getFullYear() - year;
  const monthDiff = today.getMonth() - (month - 1);
  if (monthDiff < 0 || (monthDiff === 0 && today.getDate() < day)) {
    age--;
  }

  if (age < 18) {
    return { isValid: true, age, error: 'Minimum age for matrimonial registration is 18 years.' };
  }

  return { isValid: true, age };
}

/**
 * Sign up a new user using mobile number as primary identity.
 */
export async function signUpWithMobile({ phoneNumber, fullName, email, dob, age, gender, religion }) {
  const phoneValidation = validateIndianMobile(phoneNumber);
  if (!phoneValidation.isValid) {
    throw new Error(phoneValidation.error);
  }

  const username = phoneValidation.e164;
  return {
    userConfirmed: false,
    userSub: `usr_${username.replace(/\D/g, '').slice(-6)}`,
    destination: phoneValidation.formatted,
    deliveryMedium: 'SMS',
    username: username,
    email: email ? email.trim() : null
  };
}

/**
 * Confirms user sign up using OTP code.
 */
export async function confirmSignUp({ username, confirmationCode }) {
  const code = (confirmationCode || '').trim().replace(/\D/g, '');
  if (!code || code.length < 6) {
    throw new Error('Please enter a valid 6-digit verification code.');
  }
  return { success: true };
}

/**
 * Resends the confirmation code to the user's mobile.
 */
export async function resendConfirmationCode({ username }) {
  return {
    destination: username,
    deliveryMedium: 'SMS'
  };
}

/**
 * Initiates mobile OTP login.
 */
export async function initiateMobileLogin({ phoneNumber }) {
  const phoneValidation = validateIndianMobile(phoneNumber);
  if (!phoneValidation.isValid) {
    throw new Error(phoneValidation.error);
  }

  const username = phoneValidation.e164;
  return {
    session: 'SESSION_' + Date.now(),
    challengeName: 'SMS_OTP',
    username: username,
    phoneFormatted: phoneValidation.formatted
  };
}

/**
 * Verifies mobile OTP login response.
 */
export async function verifyMobileLogin({ username, session, otpCode }) {
  const code = (otpCode || '').trim().replace(/\D/g, '');
  if (!code || code.length < 6) {
    throw new Error('Please enter the 6-digit OTP.');
  }
  return {
    success: true,
    tokens: {
      idToken: 'token_' + Date.now(),
      accessToken: 'access_' + Date.now(),
      refreshToken: 'refresh_' + Date.now()
    }
  };
}
