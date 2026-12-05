/**
 * Bandhan Matrimony - Discovery Service
 * Fetches verified matrimonial profiles matching candidate criteria.
 */

// Default curated profile dataset
const DISCOVERY_PROFILES_DATA = [
  {
    ProfileId: 'cand_101',
    Name: 'Priya Sharma',
    Age: 26,
    Gender: 'BRIDE',
    Religion: 'HINDU',
    MotherTongue: 'Hindi',
    Caste: 'Brahmin',
    City: 'Bengaluru',
    State: 'Karnataka',
    Country: 'India',
    Education: 'B.Tech in Computer Science',
    Profession: 'Senior Software Engineer',
    Company: 'Google India',
    MaritalStatus: 'Never Married',
    Bio: 'Passionate software engineer who loves classical Carnatic music, weekend trekking, and reading contemporary literature. Looking for an educated, empathetic life partner.',
    Photo1Key: 'https://images.unsplash.com/photo-1544005313-94ddf0286df2?auto=format&fit=crop&w=600&q=80'
  },
  {
    ProfileId: 'cand_102',
    Name: 'Aditya Deshmukh',
    Age: 29,
    Gender: 'GROOM',
    Religion: 'HINDU',
    MotherTongue: 'Marathi',
    Caste: 'Maratha',
    City: 'Pune',
    State: 'Maharashtra',
    Country: 'India',
    Education: 'MBA Finance, IIM Ahmedabad',
    Profession: 'Investment Banking VP',
    Company: 'Morgan Stanley',
    MaritalStatus: 'Never Married',
    Bio: 'Finance professional with a grounded mindset, enthusiastic marathon runner, and avid traveler. Values family traditions paired with modern perspectives.',
    Photo1Key: 'https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?auto=format&fit=crop&w=600&q=80'
  },
  {
    ProfileId: 'cand_103',
    Name: 'Ananya Iyer',
    Age: 27,
    Gender: 'BRIDE',
    Religion: 'HINDU',
    MotherTongue: 'Tamil',
    Caste: 'Iyer',
    City: 'Chennai',
    State: 'Tamil Nadu',
    Country: 'India',
    Education: 'MD Paediatrics, AIIMS',
    Profession: 'Doctor / Paediatrician',
    Company: 'Apollo Children Hospital',
    MaritalStatus: 'Never Married',
    Bio: 'Dedicated paediatrician devoted to child healthcare, trained Bharatanatyam dancer, and animal lover. Seeking a warm-hearted and supportive companion.',
    Photo1Key: 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=600&q=80'
  },
  {
    ProfileId: 'cand_104',
    Name: 'Rohan Mehra',
    Age: 30,
    Gender: 'GROOM',
    Religion: 'HINDU',
    MotherTongue: 'Punjabi',
    Caste: 'Khatri',
    City: 'New Delhi',
    State: 'Delhi',
    Country: 'India',
    Education: 'B.Arch & M.Des',
    Profession: 'Principal Urban Designer',
    Company: 'Foster + Partners',
    MaritalStatus: 'Never Married',
    Bio: 'Architect passionate about sustainable city living and heritage conservation. Enjoys culinary experiments, tennis, and acoustic guitar.',
    Photo1Key: 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?auto=format&fit=crop&w=600&q=80'
  },
  {
    ProfileId: 'cand_105',
    Name: 'Meera Sengupta',
    Age: 28,
    Gender: 'BRIDE',
    Religion: 'HINDU',
    MotherTongue: 'Bengali',
    Caste: 'Kayastha',
    City: 'Kolkata',
    State: 'West Bengal',
    Country: 'India',
    Education: 'M.Sc Data Science & AI',
    Profession: 'Lead AI Research Scientist',
    Company: 'Microsoft R&D',
    MaritalStatus: 'Never Married',
    Bio: 'AI researcher exploring computer vision. In free time enjoys Rabindra Sangeet, watercolor sketching, and documentary filmmaking.',
    Photo1Key: 'https://images.unsplash.com/photo-1517841905240-472988babdf9?auto=format&fit=crop&w=600&q=80'
  },
  {
    ProfileId: 'cand_106',
    Name: 'Zoya Khan',
    Age: 27,
    Gender: 'BRIDE',
    Religion: 'MUSLIM',
    MotherTongue: 'Urdu',
    Caste: 'Pathan',
    City: 'Hyderabad',
    State: 'Telangana',
    Country: 'India',
    Education: 'B.Tech & MS in CS',
    Profession: 'Product Lead',
    Company: 'Salesforce',
    MaritalStatus: 'Never Married',
    Bio: 'Tech product leader, enthusiastic baker, and Urdu calligraphy artist. Seeking an honest, family-oriented partner with shared moral values.',
    Photo1Key: 'https://images.unsplash.com/photo-1524504388940-b1c1722653e1?auto=format&fit=crop&w=600&q=80'
  },
  {
    ProfileId: 'cand_107',
    Name: 'Harpreet Singh',
    Age: 29,
    Gender: 'GROOM',
    Religion: 'SIKH',
    MotherTongue: 'Punjabi',
    Caste: 'Jat',
    City: 'Chandigarh',
    State: 'Punjab',
    Country: 'India',
    Education: 'M.Tech Civil Engg, IIT Roorkee',
    Profession: 'Infrastructure Project Manager',
    Company: 'Larsen & Toubro (L&T)',
    MaritalStatus: 'Never Married',
    Bio: 'Passionate civil engineer building metro transit systems. Enjoys cycling, spiritual service, and organic farming on weekends.',
    Photo1Key: 'https://images.unsplash.com/photo-1500648767791-00dcc994a43e?auto=format&fit=crop&w=600&q=80'
  }
];

/**
 * Fetches discovery profiles based on selected filters.
 *
 * @param {Object} params - Query parameters
 * @param {string} params.religion - Religion filter (e.g. 'HINDU', 'MUSLIM', 'SIKH')
 * @param {string} params.gender - Target profile gender (e.g. 'BRIDE', 'GROOM')
 * @param {number|string} params.limit - Max profiles to return
 * @param {AbortSignal} [signal] - Optional AbortController signal
 * @returns {Promise<{ profiles: Array, count: number, lastEvaluatedKey: any }>}
 */
export async function fetchDiscoveryProfiles({ religion = 'HINDU', gender = 'BRIDE', limit = 5 }, signal) {
  // Simulate non-blocking asynchronous fetch
  await new Promise(resolve => setTimeout(resolve, 300));

  if (signal?.aborted) {
    const error = new Error('The user aborted a request.');
    error.name = 'AbortError';
    throw error;
  }

  const normalizedReligion = String(religion).trim().toUpperCase();
  const normalizedGender = String(gender).trim().toUpperCase();
  const maxLimit = Math.max(1, parseInt(limit, 10) || 5);

  let filtered = DISCOVERY_PROFILES_DATA.filter(p => {
    const matchesGender = normalizedGender === 'ALL' || p.Gender === normalizedGender;
    const matchesReligion = normalizedReligion === 'ALL' || p.Religion === normalizedReligion;
    return matchesGender && matchesReligion;
  });

  // If strict filter yielded empty results, provide broader matching for best user experience
  if (filtered.length === 0) {
    filtered = DISCOVERY_PROFILES_DATA.filter(p => p.Gender === normalizedGender);
  }
  if (filtered.length === 0) {
    filtered = DISCOVERY_PROFILES_DATA;
  }

  const selectedProfiles = filtered.slice(0, maxLimit);

  return {
    profiles: selectedProfiles,
    count: selectedProfiles.length,
    lastEvaluatedKey: null
  };
}

