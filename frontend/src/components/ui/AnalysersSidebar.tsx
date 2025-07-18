import { useEffect, useState, useContext } from 'react';

import { Button } from '@/components/ui/button';

import { LoaderCircle, Play, StopCircle } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { motion } from 'framer-motion';
import ControlRefsContext from '@/context/ControlRefsContext';
import { TEST_ANALYSERS, ANALYSER_HOST } from '@/config';

// ──────────────────────────────────────────────────────────────────────────────
//  Shared Constants
// ──────────────────────────────────────────────────────────────────────────────
const ANALYSER_PORTS = TEST_ANALYSERS.map((a) => a.port);

const fadeVariant = {
        hidden: { opacity: 0, y: 8 },
        show: { opacity: 1, y: 0, transition: { duration: 0.15 } },
};

export default function AnalyzerControlsSidebar() {
        const refs = useContext(ControlRefsContext);

        const [statuses, setStatuses] = useState<Record<number, boolean>>({});
        const [loadingPorts, setLoadingPorts] = useState<number[]>([]);

	// Poll analyser health every 5s
	useEffect(() => {
		const id = setInterval(refreshAll, 5000);
		refreshAll();
		return () => clearInterval(id);
	}, []);

	const refreshAll = async () => {
		const entries = await Promise.all(
			ANALYSER_PORTS.map(async (p) => {
                                try {
                                        const res = await fetch(`http://${ANALYSER_HOST}:${p}/heartbeat`);
					if (!res.ok) throw new Error();
					const data = await res.json();
					return [p, Boolean(data.alive)] as const;
					// eslint-disable-next-line @typescript-eslint/no-unused-vars
				} catch (_) {
					return [p, false] as const;
				}
			})
		);
		setStatuses(Object.fromEntries(entries));
	};

	const setAnalyserState = async (port: number, up: boolean) => {
		try {
			setLoadingPorts((prev) => [...prev, port]);
                        await fetch(`http://${ANALYSER_HOST}:${port}/internal/simulate/${up ? 'begin' : 'fail'}`, {
				method: 'POST',
			});
			await refreshAll();
		} catch (err) {
			console.error(err);
		} finally {
			setLoadingPorts((prev) => prev.filter((p) => p !== port));
		}
	};

	return (
                <aside className="w-full border-b bg-card/40 p-6 space-y-6">
			<h3 className="font-semibold text-sm">Analyser Controls</h3>
			<div className="space-y-2 max-h-[70vh] overflow-y-auto pr-1">
				{ANALYSER_PORTS.map((p) => {
					const alive = statuses[p];
					const loading = loadingPorts.includes(p);
					return (
						<motion.div
							key={p}
							variants={fadeVariant}
							initial="hidden"
							animate="show"
							className="flex items-center justify-between rounded-lg border px-3 py-2"
						>
							<div className="flex items-center gap-2">
								<span className="text-xs font-mono text-muted-foreground">analyser-{p}</span>
								<Badge variant={alive ? 'secondary' : 'destructive'} className="text-[10px]">
									{alive ? 'Active' : 'Down'}
								</Badge>
								{loading && <LoaderCircle className="h-3 w-3 animate-spin" />}
							</div>
							<div className="space-x-1">
                                                                <Button
                                                                        ref={refs ? (el => { if (el) refs.analyserStart.current[p] = el; }) : undefined}
                                                                        size="icon"
                                                                        variant="outline"
                                                                        onClick={() => setAnalyserState(p, true)}
                                                                        disabled={alive || loading}
                                                                        className="h-7 w-7"
                                                                >
									<Play className="h-4 w-4" />
								</Button>
                                                                <Button
                                                                        ref={refs ? (el => { if (el) refs.analyserStop.current[p] = el; }) : undefined}
                                                                        size="icon"
                                                                        variant="destructive"
                                                                        onClick={() => setAnalyserState(p, false)}
                                                                        disabled={!alive || loading}
                                                                        className="h-7 w-7"
                                                                >
									<StopCircle className="h-4 w-4" />
								</Button>
							</div>
						</motion.div>
					);
				})}
			</div>
		</aside>
	);
}
