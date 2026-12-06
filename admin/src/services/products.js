import { envelope, request } from '#shared/api/client.js';
import { routes } from './routes.js';

const fields = [
  'name',
  'vendorId',
  'category',
  'photo',
  'price',
  'stock',
  'weightGrams',
  'unit',
  'warnAt',
  'unitCost',
  'featured',
  'badge',
  'description',
  'listed',
  'previousStock',
];
const numeric = new Set(['price', 'stock', 'weightGrams', 'warnAt', 'unitCost', 'previousStock']);
export function saveProduct(product, token) {
  const body = Object.fromEntries(
    fields
      .filter((f) => product[f] != null)
      .map((f) => [f, numeric.has(f) ? Number(product[f]) : product[f]]),
  );
  return product.id
    ? request(routes.product.update(product.id), { method: 'PUT', body, token })
    : request(routes.product.create, { method: 'POST', body, token });
}
export const productDetails = (id, token) => request(routes.product.details(id), { token });
export const archiveProduct = (id, token) =>
  request(routes.product.archive(id), { method: 'DELETE', token });
export async function productPage(params, token, signal) {
  const dto = await envelope(routes.product.all + '?' + new URLSearchParams(params), {
    token,
    signal,
  });
  return { items: dto.content, total: dto.rowCount, ...dto.pagination };
}
