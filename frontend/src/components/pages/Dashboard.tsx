import { useState, useEffect, useCallback, useRef, useMemo } from 'react';

import { Card } from '@/components/ui/card';

import {
    LineChart,
    Line,
    XAxis,
    YAxis,
    Tooltip,
    ResponsiveContainer,
    PieChart,
    Pie,
    Cell,
    Legend,
    Label,
} from 'recharts';

import { motion } from 'framer-motion';

const ANALYSER_PORTS = [8001, 8002, 8003, 8004, 8005, 8006];

export default function Dashboard() {
        const [packetSeries, setPacketSeries] = useState<Record<string, number>[]>([]);
        const [messageSeries, setMessageSeries] = useState<Record<string, number>[]>([]);
        const [packetRateSeries, setPacketRateSeries] = useState<Record<string, number>[]>([]);
        const [messageRateSeries, setMessageRateSeries] = useState<Record<string, number>[]>([]);

        const lastSnapshot = useRef<{ packets: Record<string, number>; messages: Record<string, number>; ts: number }>();

	// eslint-disable-next-line @typescript-eslint/no-explicit-any
        const [pieData, setPieData] = useState<any[]>([]);
        const sortedPieData = useMemo(
                () =>
                        pieData
                                .slice()
                                .sort(
                                        (a, b) =>
                                                Number(a.name.split('-')[1]) -
                                                Number(b.name.split('-')[1])
                                ),
                [pieData]
        );
	const COLORS = ['#8884d8', '#82ca9d', '#ffc658', '#ff7f50', '#8dd1e1', '#a4de6c'];

        const fetchMetrics = useCallback(async () => {
                try {
                        // Fetch analyser metrics
                        const packets: Record<string, number> = {};
                        const messages: Record<string, number> = {};
			await Promise.all(
				ANALYSER_PORTS.map(async (port) => {
					const jsonObj = await fetch(`http://localhost:${port}/custom_metrics`).then((r) => r.json());
					// regex match
					const pktMatch = jsonObj?.packets;
					const msgMatch = jsonObj?.messages;
					if (pktMatch) packets[`analyser-${port}`] = Number(pktMatch);
					if (msgMatch) messages[`analyser-${port}`] = Number(msgMatch);
				})
			);

			// line chart dataset – each analyser as separate line, but recharts wants array of points
                        const ts = Date.now();
                        const combined: Record<string, number> = { time: ts };
                        const combinedMsg: Record<string, number> = { time: ts };
                        const ratePkt: Record<string, number> = { time: ts };
                        const rateMsg: Record<string, number> = { time: ts };
                        const last = lastSnapshot.current;
                        const delta = last ? (ts - last.ts) / 1000 : 5;

                        for (const [k, v] of Object.entries(packets)) {
                                combined[k] = v;
                                const prev = last?.packets[k] ?? v;
                                ratePkt[k] = (v - prev) / delta;
                        }
                        for (const [k, v] of Object.entries(messages)) {
                                combinedMsg[k] = v;
                                const prev = last?.messages[k] ?? v;
                                rateMsg[k] = (v - prev) / delta;
                        }
                        setPacketSeries((s) => [...s.slice(-29), combined]);
                        setMessageSeries((s) => [...s.slice(-29), combinedMsg]);
                        setPacketRateSeries((s) => [...s.slice(-29), ratePkt]);
                        setMessageRateSeries((s) => [...s.slice(-29), rateMsg]);

                        lastSnapshot.current = { packets, messages, ts };

                        setPieData(
                                Object.entries(messages)
                                        .sort(
                                                ([a], [b]) =>
                                                        Number(a.split('-')[1]) -
                                                        Number(b.split('-')[1])
                                        )
                                        .map(([name, value]) => ({ name, value }))
                        );
		} catch (e) {
			console.error(e);
		}
	}, []);

	useEffect(() => {
		fetchMetrics();
		const id = setInterval(fetchMetrics, 5000);
		return () => clearInterval(id);
	}, [fetchMetrics]);

        return (
                <motion.div
                        className="flex-1 overflow-y-auto p-6"
                        initial={{ opacity: 0 }}
                        animate={{ opacity: 1 }}
                        transition={{ duration: 0.15 }}
                >
                        <div className="grid gap-6 md:grid-cols-2 lg:grid-cols-3">
                                <Card className="p-4">
                                        <h2 className="font-semibold mb-2">Packets per Analyser (cumulative)</h2>
                                        <ResponsiveContainer width="100%" height={250}>
                                                <LineChart data={packetSeries} margin={{ right: 40 }}>
                                                        <XAxis dataKey="time" tickFormatter={(t) => new Date(t).toLocaleTimeString()}>
                                                                <Label value="Time" offset={0} position="insideBottomRight" />
                                                        </XAxis>
                                                        <YAxis allowDecimals={false}>
                                                                <Label value="Packets" angle={-90} position="insideLeft" />
                                                        </YAxis>
                                                        <Tooltip labelFormatter={(t) => new Date(Number(t)).toLocaleTimeString()} />
                                                        <Legend />
                                                        {ANALYSER_PORTS.map((p, idx) => (
                                                                <Line
                                                                        key={p}
                                                                        type="monotone"
                                                                        dataKey={`analyser-${p}`}
                                                                        stroke={COLORS[idx % COLORS.length]}
                                                                        dot={false}
                                                                        isAnimationActive={false}
                                                                />
                                                        ))}
                                                </LineChart>
                                        </ResponsiveContainer>
                                </Card>

                                <Card className="p-4">
                                        <h2 className="font-semibold mb-2">Messages per Analyser (cumulative)</h2>
                                        <ResponsiveContainer width="100%" height={250}>
                                                <LineChart data={messageSeries} margin={{ right: 40 }}>
                                                        <XAxis dataKey="time" tickFormatter={(t) => new Date(t).toLocaleTimeString()}>
                                                                <Label value="Time" offset={0} position="insideBottomRight" />
                                                        </XAxis>
                                                        <YAxis allowDecimals={false}>
                                                                <Label value="Messages" angle={-90} position="insideLeft" />
                                                        </YAxis>
                                                        <Tooltip labelFormatter={(t) => new Date(Number(t)).toLocaleTimeString()} />
                                                        <Legend />
                                                        {ANALYSER_PORTS.map((p, idx) => (
                                                                <Line
                                                                        key={p}
                                                                        type="monotone"
                                                                        dataKey={`analyser-${p}`}
                                                                        stroke={COLORS[idx % COLORS.length]}
                                                                        dot={false}
                                                                        isAnimationActive={false}
                                                                />
                                                        ))}
                                                </LineChart>
                                        </ResponsiveContainer>
                                </Card>

                                <Card className="p-4">
                                        <h2 className="font-semibold mb-2">Packets / s</h2>
                                        <ResponsiveContainer width="100%" height={250}>
                                                <LineChart data={packetRateSeries} margin={{ right: 40 }}>
                                                        <XAxis dataKey="time" tickFormatter={(t) => new Date(t).toLocaleTimeString()}>
                                                                <Label value="Time" offset={0} position="insideBottomRight" />
                                                        </XAxis>
                                                        <YAxis allowDecimals={false}>
                                                                <Label value="Pkt/s" angle={-90} position="insideLeft" />
                                                        </YAxis>
                                                        <Tooltip labelFormatter={(t) => new Date(Number(t)).toLocaleTimeString()} />
                                                        <Legend />
                                                        {ANALYSER_PORTS.map((p, idx) => (
                                                                <Line
                                                                        key={p}
                                                                        type="monotone"
                                                                        dataKey={`analyser-${p}`}
                                                                        stroke={COLORS[idx % COLORS.length]}
                                                                        dot={false}
                                                                        isAnimationActive={false}
                                                                />
                                                        ))}
                                                </LineChart>
                                        </ResponsiveContainer>
                                </Card>

                                <Card className="p-4">
                                        <h2 className="font-semibold mb-2">Messages / s</h2>
                                        <ResponsiveContainer width="100%" height={250}>
                                                <LineChart data={messageRateSeries} margin={{ right: 40 }}>
                                                        <XAxis dataKey="time" tickFormatter={(t) => new Date(t).toLocaleTimeString()}>
                                                                <Label value="Time" offset={0} position="insideBottomRight" />
                                                        </XAxis>
                                                        <YAxis allowDecimals={false}>
                                                                <Label value="Msg/s" angle={-90} position="insideLeft" />
                                                        </YAxis>
                                                        <Tooltip labelFormatter={(t) => new Date(Number(t)).toLocaleTimeString()} />
                                                        <Legend />
                                                        {ANALYSER_PORTS.map((p, idx) => (
                                                                <Line
                                                                        key={p}
                                                                        type="monotone"
                                                                        dataKey={`analyser-${p}`}
                                                                        stroke={COLORS[idx % COLORS.length]}
                                                                        dot={false}
                                                                        isAnimationActive={false}
                                                                />
                                                        ))}
                                                </LineChart>
                                        </ResponsiveContainer>
                                </Card>

                                <Card className="p-4 md:col-span-2 lg:col-span-3">
                                        <h2 className="font-semibold mb-2">Messages Distribution</h2>
                                        <ResponsiveContainer width="100%" height={300}>
                                                <PieChart>
                                                        <Pie
                                                                dataKey="value"
                                                                data={sortedPieData}
                                                                outerRadius={100}
                                                                label={(d) => d.name.replace('analyser-', '')}
                                                                isAnimationActive={false}
                                                        >
                                                                {sortedPieData.map((entry, index) => (
                                                                        <Cell key={`c-${index}`} fill={COLORS[index % COLORS.length]} />
                                                                ))}
                                                        </Pie>
                                                        <Tooltip />
                                                        <Legend layout="vertical" align="right" verticalAlign="middle" />
                                                </PieChart>
                                        </ResponsiveContainer>
                                </Card>
                        </div>
                </motion.div>
        );
}
