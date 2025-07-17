import { useEffect, useState, useContext } from 'react';

import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Play, StopCircle } from 'lucide-react';
import ControlRefsContext from '@/context/ControlRefsContext';
import { motion } from 'framer-motion';
import { ResponsiveContainer, LineChart, Line, XAxis, YAxis, Tooltip } from 'recharts';

const LOCUST_MASTER = 'http://localhost:8089';

interface SwarmMetrics {
	totalRequests: number;
	totalFailures: number;
	currentRps: number;
	avgResponseTime: number;
	users: number;
}

type MetricsSnapshot = SwarmMetrics & { ts: number };

const fadeVariant = {
        hidden: { opacity: 0, y: 8 },
        show: { opacity: 1, y: 0, transition: { duration: 0.15 } },
};

export default function SwarmControlsSidebar() {
        const refs = useContext(ControlRefsContext);

        const [swarming, setSwarming] = useState(false);
        const [maxUsers, setMaxUsers] = useState(100);
        const [hatchRate, setHatchRate] = useState(10);
        const [metrics, setMetrics] = useState<SwarmMetrics | null>(null);
        const [metricsHistory, setMetricsHistory] = useState<MetricsSnapshot[]>([]);

	// Fetch live metrics every 2s while swarming
	useEffect(() => {
		if (!swarming) return;
		const id = setInterval(fetchMetrics, 2000);
		fetchMetrics();
		return () => clearInterval(id);
		// eslint-disable-next-line react-hooks/exhaustive-deps
	}, [swarming]);

	const fetchMetrics = async () => {
		try {
			const res = await fetch(`${LOCUST_MASTER}/stats/requests`);
			if (!res.ok) return;
			const data = await res.json();
			const firstRow = data?.stats?.[0] ?? {};
			const newMetrics: SwarmMetrics = {
				totalRequests: firstRow.num_requests ?? 0,
				avgResponseTime: firstRow.avg_response_time ?? 0,
				totalFailures: data.total_fail_per_sec ?? 0,
				currentRps: data.total_rps ?? 0,
				users: data.user_count ?? 0,
			};
			setMetrics(newMetrics);
			setMetricsHistory((prev) => {
				const next = [...prev.slice(-59), { ...newMetrics, ts: Date.now() }];
				return next;
			});
		} catch (err) {
			console.error('Failed to fetch metrics:', err);
			setMetrics(null);
		}
	};

        const startSwarm = async () => {
                try {
                        await fetch(`${LOCUST_MASTER}/swarm`, {
                                method: 'POST',
                                headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                                body: new URLSearchParams({
                                        user_count: String(maxUsers),
                                        spawn_rate: String(hatchRate),
                                }),
                        });
                        setSwarming(true);
                } catch (err) {
                        console.error(err);
                }
        };

        const stopSwarm = async () => {
                try {
                        await fetch(`${LOCUST_MASTER}/stop`, { method: 'GET' });
                        setSwarming(false);
                } catch (err) {
                        console.error(err);
                }
        };

	return (
                <aside className="h-full w-full shrink-0 border-b bg-card/40 p-6 space-y-6 flex flex-col">
			{/* Swarm controls */}
			<motion.div variants={fadeVariant} initial="hidden" animate="show">
				<h3 className="font-semibold text-sm mb-2">Locust Swarm</h3>
				<div className="flex items-center gap-2 mb-3">
					<p className="text-xs text-muted-foreground">Max Concurrent Users:</p>
					<Input
						type="number"
						min={1}
						value={maxUsers}
						onChange={(e) => setMaxUsers(+e.target.value)}
						className="flex-1"
						placeholder="Max users"
					/>
				</div>
				<div className="flex items-center gap-2 mb-3">
					<p className="text-xs text-muted-foreground">Hatch Rate (users/s):</p>
					<Input
						type="number"
						min={1}
						value={hatchRate}
						onChange={(e) => setHatchRate(+e.target.value)}
						className="flex-1"
						placeholder="Hatch rate/s"
					/>
				</div>
                                {!swarming ? (
                                        <Button
                                                ref={refs ? refs.swarmStart : undefined}
                                                onClick={startSwarm}
                                                variant="secondary"
                                                className="w-full flex items-center gap-2"
                                                size="sm"
                                        >
                                                <Play className="h-4 w-4" />
                                                Start Swarm
                                        </Button>
                                ) : (
                                        <Button
                                                ref={refs ? refs.swarmStop : undefined}
                                                onClick={stopSwarm}
                                                variant="destructive"
                                                className="w-full flex items-center gap-2"
                                                size="sm"
                                        >
                                                <StopCircle className="h-4 w-4" />
                                                Stop Swarm
                                        </Button>
                                )}
			</motion.div>

			{/* Live metrics */}
			{metrics && (
				<motion.div variants={fadeVariant} initial="hidden" animate="show" className="space-y-4 flex-1 overflow-y-auto">
					<div className="space-y-2">
						<h3 className="font-semibold text-sm">Current Snapshot</h3>
						<div className="grid grid-cols-2 gap-2">
							{(
								[
									['Users', metrics.users],
									['RPS', metrics.currentRps.toFixed(1)],
									['Requests', metrics.totalRequests],
									['Failures', metrics.totalFailures],
									['Avg Response', `${metrics.avgResponseTime.toFixed(1)} ms`],
								] as const
							).map(([label, value]) => (
								<Card key={label} className="shadow-sm">
									<CardHeader className="p-2 pb-0">
										<CardTitle className="text-xs font-medium text-muted-foreground">{label}</CardTitle>
									</CardHeader>
									<CardContent className="p-2 pt-1">
										<span className="text-sm font-semibold tabular-nums">{value}</span>
									</CardContent>
								</Card>
							))}
						</div>
					</div>

                                        {metricsHistory.length > 2 && (
                                                <div className="space-y-3 pt-2">
                                                        <h4 className="text-xs font-medium text-muted-foreground">Trend (≈ last {metricsHistory.length * 2}s)</h4>
                                                        {(
                                                                [
                                                                        ['currentRps', 'RPS'],
                                                                        ['totalFailures', 'Fails/s'],
                                                                        ['avgResponseTime', 'Avg ms'],
                                                                        ['users', 'Users'],
                                                                ] as const
                                                        ).map(([key, label]) => (
                                                                <div key={key} className="h-16 w-full">
                                                                        <span className="text-[10px]">{label}</span>
                                                                        <ResponsiveContainer width="100%" height="100%">
                                                                                <LineChart data={metricsHistory} margin={{ top: 0, right: 4, left: 0, bottom: 0 }}>
                                                                                        <XAxis dataKey="ts" hide />
                                                                                        <YAxis width={28} tickFormatter={(v) => Number(v).toFixed(0)} />
                                                                                        <Tooltip labelFormatter={(t) => new Date(Number(t)).toLocaleTimeString()} />
                                                                                        <Line type="monotone" dataKey={key} strokeWidth={2} dot={false} isAnimationActive={false} stroke="#8884d8" />
                                                                                </LineChart>
                                                                        </ResponsiveContainer>
                                                                </div>
                                                        ))}
                                                </div>
                                        )}
				</motion.div>
			)}
		</aside>
	);
}
