// App.tsx
import { useState } from 'react';
import { BrowserRouter as Router, Routes, Route } from 'react-router-dom';

import Dashboard from '@/components/pages/Dashboard';
import AddAnalyser from '@/components/pages/AddAnalyser';

import NavigationSidebar from '@/components/ui/NavigationSidebar';
import SwarmControlsSidebar from '@/components/ui/SwarmSidebar';
import AnalyzerControlsSidebar from '@/components/ui/AnalysersSidebar';
import TestSidebar from '@/components/ui/TestSidebar';
import { ControlRefsProvider } from '@/context/ControlRefsContext';

export default function App() {
        const [refreshTick, setRefreshTick] = useState(0);

        return (
                <Router>
                        <ControlRefsProvider>
                                <div className="flex h-screen bg-background text-foreground">
                                        {/* ───────── left controls column ───────── */}
                                        <aside className="flex flex-col shrink-0 w-96 border-r bg-card/40 overflow-y-auto">
                                                <NavigationSidebar />
                                                <AnalyzerControlsSidebar />
                                                <SwarmControlsSidebar />
                                        </aside>

                                        {/* ───────── routed pages ───────── */}
                                        <main className="flex-1 overflow-y-auto">
                                                <Routes>
                                                        <Route path="/" element={<Dashboard key={refreshTick} />} />
                                                        <Route path="/add-analyser" element={<AddAnalyser />} />
                                                </Routes>
                                        </main>

                                        {/* ───────── right test column ───────── */}
                                        <aside className="w-80 shrink-0 border-l bg-card/40 overflow-y-auto">
                                                <TestSidebar />
                                        </aside>
                                </div>
                        </ControlRefsProvider>
                </Router>
        );
}
