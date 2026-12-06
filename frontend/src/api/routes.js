export const API_ROOT = '/api/v1';
const segment = (id) => encodeURIComponent(id);
export const routes = {
  auth: {
    login: '/auth/login',
    staff: '/auth/staff-login',
    vendor: '/auth/vendor-login',
    desk: '/auth/desk/login',
    logout: '/auth/logout',
  },
  product: {
    all: '/product/all-products',
    create: '/product/create',
    details: (id) => `/product/details/${segment(id)}`,
    update: (id) => `/product/update/${segment(id)}`,
    archive: (id) => `/product/delete/${segment(id)}`,
  },
  backup: (id) => `/staff/studio/backups/${segment(id)}`,
};
