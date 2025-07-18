import { useCallback, useEffect, useState } from 'react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Separator } from '@/components/ui/separator';
import { motion } from 'framer-motion';
import { DISTRIBUTOR_API, TEST_ANALYSERS } from '@/config';

// ──────────────────────────────────────────────────────────────────────────────
//  Constants
// ──────────────────────────────────────────────────────────────────────────────

const TEST_PORTS = TEST_ANALYSERS.map((a) => a.port);
const DEFAULT_ANALYSER_HOST =
        import.meta.env.VITE_DEFAULT_ANALYSER_HOST ?? 'localhost';

// ──────────────────────────────────────────────────────────────────────────────
//  Types
// ──────────────────────────────────────────────────────────────────────────────

type Analyser = {
	name: string;
	uuid: string;
	url: string;
	weight: number;
};

// ──────────────────────────────────────────────────────────────────────────────
//  Component
// ──────────────────────────────────────────────────────────────────────────────

export default function ManageAnalysersPage() {
	// ─────────────── State ───────────────
	const [analysers, setAnalysers] = useState<Analyser[]>([]);
	const [loading, setLoading] = useState(false);
	const [error, setError] = useState<string | null>(null);

	// Form fields
	const [name, setName] = useState('');
	const [uuid, setUuid] = useState('');
        const [host, setHost] = useState(DEFAULT_ANALYSER_HOST);
        const [port, setPort] = useState(TEST_ANALYSERS[0].port);
	const [weight, setWeight] = useState(1);
	const [status, setStatus] = useState<string | null>(null);

	// ─────────────── Helpers ───────────────
	const fetchAnalysers = useCallback(async () => {
		setLoading(true);
		setError(null);
		try {
			const res = await fetch(`${DISTRIBUTOR_API}/analyser`);
			if (!res.ok) throw new Error(await res.text());
			const data: Analyser[] = await res.json();
			setAnalysers(data);
		} catch (err) {
			setError(`Failed to load analysers: ${String(err)}`);
		} finally {
			setLoading(false);
		}
	}, []);

	// Initial load
	useEffect(() => {
		fetchAnalysers();
	}, [fetchAnalysers]);

	// Register a single analyser (form submit)
	const registerAnalyser = async () => {
		setStatus(null);
		try {
			const url = `http://${host}:${port}`;
			await fetch(`${DISTRIBUTOR_API}/analyser`, {
				method: 'POST',
				headers: { 'Content-Type': 'application/json' },
				body: JSON.stringify({ name, uuid, url, weight }),
			});
			setStatus('✔ Registered');
			fetchAnalysers();
		} catch {
			setStatus('✖ Failed');
		}
	};

	// Auto‑add a batch of dummy analysers for testing
        const autoAddTestAnalysers = async () => {
                setStatus(null);
                try {
                        await Promise.all(
                                TEST_ANALYSERS.map(async (a) => {
                                        const body = {
                                                name: `Analyser-${a.port}`,
                                                uuid: `analyser-${a.port}`,
                                                url: a.url,
                                                weight: a.weight,
                                        };
                                        await fetch(`${DISTRIBUTOR_API}/analyser`, {
                                                method: 'POST',
                                                headers: { 'Content-Type': 'application/json' },
                                                body: JSON.stringify(body),
                                        });
                                })
                        );
                        setStatus('✔ Added test analysers');
                        fetchAnalysers();
                } catch {
                        setStatus('✖ Failed to add tests');
                }
        };

	// ─────────────── UI ───────────────
	return (
		<motion.div
			className="flex-1 overflow-y-auto p-6 flex flex-col gap-6"
			initial={{ opacity: 0, y: 8 }}
			animate={{ opacity: 1, y: 0, transition: { duration: 0.15 } }}
		>
			{/* Register form */}
			<Card className="max-w-2xl mx-auto w-full p-6 space-y-4">
				<CardHeader>
					<CardTitle className="text-lg font-semibold">Register New Analyser</CardTitle>
				</CardHeader>
				<CardContent className="space-y-4">
					<div className="space-y-2">
						<Label>Name</Label>
						<Input value={name} onChange={(e) => setName(e.target.value)} />
					</div>
					<div className="space-y-2">
						<Label>UUID</Label>
						<Input value={uuid} onChange={(e) => setUuid(e.target.value)} />
					</div>
					<div className="flex gap-4">
						<div className="flex-1 space-y-2">
							<Label>Host</Label>
							<Input value={host} onChange={(e) => setHost(e.target.value)} />
						</div>
						<div className="flex-1 space-y-2">
							<Label>Port</Label>
							<Input type="number" value={port} onChange={(e) => setPort(Number(e.target.value))} />
						</div>
					</div>
					<div className="space-y-2">
						<Label>Weight</Label>
						<Input type="number" min={0} step={0.1} value={weight} onChange={(e) => setWeight(Number(e.target.value))} />
					</div>
					<div className="flex gap-4 flex-wrap">
						<Button className="flex-1" onClick={registerAnalyser}>
							Add Analyser
						</Button>
						<Button variant="secondary" className="flex-1" onClick={autoAddTestAnalysers}>
							Auto-add Test Analysers (Docker Configed)
						</Button>
						<Button variant="ghost" onClick={fetchAnalysers}>
							Refresh List
						</Button>
					</div>
					{status && <p className="text-center text-sm mt-2">{status}</p>}
				</CardContent>
			</Card>

			{/* Divider */}
			<Separator className="my-4" />

			{/* List of registered analysers */}
			<Card className="max-w-5xl w-full mx-auto p-6">
				<CardHeader>
					<CardTitle className="text-lg font-semibold flex items-center gap-2">
						Registered Analysers
						{loading && (
							<motion.span
								className="inline-block h-2 w-2 rounded-full bg-muted-foreground"
								animate={{ scale: [1, 1.5, 1], opacity: [0.8, 1, 0.8] }}
								transition={{ repeat: Infinity, duration: 0.8 }}
							/>
						)}
					</CardTitle>
				</CardHeader>
				<CardContent>
					{error && <p className="text-destructive mb-4 text-sm font-medium">{error}</p>}
					{analysers.length === 0 && !loading ? (
						<p className="text-sm text-muted-foreground">No analysers registered.</p>
					) : (
						<ul className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
							{analysers.map((a) => (
								<li key={a.uuid}>
									<Card className="p-4 space-y-2 shadow-sm hover:shadow-md transition-shadow">
										<p className="font-medium truncate">{a.name}</p>
										<p className="text-xs break-all text-muted-foreground">{a.url}</p>
										<div className="flex justify-between text-xs text-muted-foreground">
											<span>UUID:</span>
											<span className="truncate max-w-[160px]">{a.uuid}</span>
										</div>
										<div className="flex justify-between text-xs text-muted-foreground">
											<span>Weight:</span>
											<span>{a.weight}</span>
										</div>
									</Card>
								</li>
							))}
						</ul>
					)}
				</CardContent>
			</Card>
		</motion.div>
	);
}
