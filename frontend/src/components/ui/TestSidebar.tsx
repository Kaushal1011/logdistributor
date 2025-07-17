import { useContext, useState } from 'react';
import { Button } from '@/components/ui/button';
import ControlRefsContext from '@/context/ControlRefsContext';
import Modal from '@/components/ui/Modal';

const ANALYSER_PORTS = [8001, 8002, 8003, 8004, 8005, 8006];

const sleep = (ms: number) => new Promise((r) => setTimeout(r, ms));

export default function TestSidebar() {
    const refs = useContext(ControlRefsContext);
    const [modalOpen, setModalOpen] = useState(false);
    const [modalMessage, setModalMessage] = useState('');

    if (!refs) return null;

    const runTest1 = async () => {
        ANALYSER_PORTS.forEach((p) => refs.analyserStart.current[p]?.click());
        refs.swarmStart.current?.click();
        await sleep(200000);
        refs.swarmStop.current?.click();
        setModalMessage('Test 1 completed');
        setModalOpen(true);
    };

    const runTest2 = async () => {
        ANALYSER_PORTS.forEach((p) => refs.analyserStart.current[p]?.click());
        refs.swarmStart.current?.click();
        await sleep(80000);
        refs.analyserStop.current[ANALYSER_PORTS[0]]?.click();
        refs.analyserStop.current[ANALYSER_PORTS[1]]?.click();
        await sleep(40000);
        refs.analyserStart.current[ANALYSER_PORTS[0]]?.click();
        refs.analyserStart.current[ANALYSER_PORTS[1]]?.click();
        await sleep(80000);
        refs.swarmStop.current?.click();
        setModalMessage('Test 2 completed');
        setModalOpen(true);
    };

    return (
        <aside className="w-full bg-card/40 p-6 space-y-4">
            <h3 className="font-semibold text-sm">Automated Tests</h3>
            <div className="space-y-2">
                <Button onClick={runTest1} className="w-full" variant="secondary">
                    Run Test 1: swarm 200s all analysers active
                </Button>
                <Button onClick={runTest2} className="w-full" variant="secondary">
                    Run Test 2: swarm 200s stop two 80-120-80s
                </Button>
            </div>
            <Modal open={modalOpen} onClose={() => setModalOpen(false)}>
                <p>{modalMessage}</p>
            </Modal>
        </aside>
    );
}
