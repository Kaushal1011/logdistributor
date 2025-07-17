import { useContext } from 'react';
import { Button } from '@/components/ui/button';
import ControlRefsContext from '@/context/ControlRefsContext';

const ANALYSER_PORTS = [8001, 8002, 8003, 8004, 8005, 8006];

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));

export default function TestSidebar() {
    const refs = useContext(ControlRefsContext);

    if (!refs) return null;

    const runTest1 = async () => {
        ANALYSER_PORTS.forEach((p) => refs.analyserStart.current[p]?.click());
        refs.swarmStart.current?.click();
        await sleep(10000);
        refs.swarmStop.current?.click();
    };

    const runTest2 = async () => {
        ANALYSER_PORTS.forEach((p) => refs.analyserStart.current[p]?.click());
        refs.swarmStart.current?.click();
        await sleep(4000);
        refs.analyserStop.current[ANALYSER_PORTS[0]]?.click();
        refs.analyserStop.current[ANALYSER_PORTS[1]]?.click();
        await sleep(2000);
        refs.analyserStart.current[ANALYSER_PORTS[0]]?.click();
        refs.analyserStart.current[ANALYSER_PORTS[1]]?.click();
        await sleep(4000);
        refs.swarmStop.current?.click();
    };

    return (
        <aside className="w-80 border-r bg-card/40 p-6 space-y-4">
            <h3 className="font-semibold text-sm">Automated Tests</h3>
            <div className="space-y-2">
                <Button onClick={runTest1} className="w-full" variant="secondary">
                    Run Test 1: swarm 10s all analysers active
                </Button>
                <Button onClick={runTest2} className="w-full" variant="secondary">
                    Run Test 2: swarm 10s stop two 4-6s
                </Button>
            </div>
        </aside>
    );
}
