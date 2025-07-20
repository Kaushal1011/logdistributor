import { useEffect, useState } from 'react';
import { Badge } from '@/components/ui/badge';
import { DISTRIBUTOR_API } from '@/config';

export default function StatusBar() {
  const [healthy, setHealthy] = useState<boolean | null>(null);
  const [count, setCount] = useState<number>(0);

  useEffect(() => {
    const fetchStatus = async () => {
      try {
        const healthUrl = DISTRIBUTOR_API.replace('/distributor', '') + '/health';
        const res = await fetch(healthUrl);
        setHealthy(res.ok);
      } catch {
        setHealthy(false);
      }
      try {
        const res = await fetch(`${DISTRIBUTOR_API}/analyser`);
        if (res.ok) {
          const data = await res.json();
          setCount(Array.isArray(data) ? data.length : 0);
        } else {
          setCount(0);
        }
      } catch {
        setCount(0);
      }
    };
    fetchStatus();
    const id = setInterval(fetchStatus, 5000);
    return () => clearInterval(id);
  }, []);

  return (
    <header className="w-full border-b bg-card/70 px-4 py-2 text-sm flex justify-between">
      <span className="flex items-center gap-2">
        Distributor
        {healthy === null ? (
          <Badge variant="outline">...</Badge>
        ) : healthy ? (
          <Badge variant="secondary">Healthy</Badge>
        ) : (
          <Badge variant="destructive">Down</Badge>
        )}
      </span>
      <span className="flex items-center gap-2">
        Analysers <Badge variant="secondary">{count}</Badge>
      </span>
    </header>
  );
}
