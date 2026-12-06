// Only catalog facts supplied by the selected product. No fabricated discounts, reviews or stock claims.
export function campaignDraft(channel, language, store, offer) {
  const bn = language === 'বাংলা';
  switch (channel) {
    case 'Ad headline':
      return bn ? `${store}-এ ${offer}` : `Shop ${offer} at ${store}`;
    case 'Email introduction':
      return bn
        ? `প্রিয় ক্রেতা,\n${store}-এ দেখে নিন ${offer}। বিস্তারিত জানতে দোকানে আসুন।`
        : `Hello,\nExplore ${offer} at ${store}. Visit our store for product details.`;
    default:
      return bn
        ? `${store}-এর সংগ্রহে ${offer}। পণ্যটি দেখুন ও আপনার অর্ডার দিন।`
        : `Discover ${offer} at ${store}. View the product and place your order.`;
  }
}
