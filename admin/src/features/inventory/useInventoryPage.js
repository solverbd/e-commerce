import { useEffect, useState } from 'react';
import { productPage } from '../../services/products.js';

export function useInventoryPage(token, page, q, status, revision) {
  const [state, setState] = useState({});
  useEffect(() => {
    if (!token) {
      setState({});
      return;
    }
    const controller = new AbortController();
    setState({ loading: true });
    productPage({ page, q, size: 25, status }, token, controller.signal).then(
      (result) => {
        if (!controller.signal.aborted) setState(result);
      },
      (e) => {
        if (!controller.signal.aborted) setState({ error: e.message });
      },
    );
    return () => controller.abort();
  }, [token, page, q, status, revision]);
  return state;
}
