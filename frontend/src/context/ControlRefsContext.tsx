import { createContext, useRef, ReactNode } from 'react';

export interface ControlRefs {
    swarmStart: React.MutableRefObject<HTMLButtonElement | null>;
    swarmStop: React.MutableRefObject<HTMLButtonElement | null>;
    analyserStart: React.MutableRefObject<Record<number, HTMLButtonElement | null>>;
    analyserStop: React.MutableRefObject<Record<number, HTMLButtonElement | null>>;
}

const ControlRefsContext = createContext<ControlRefs | null>(null);

export function ControlRefsProvider({ children }: { children: ReactNode }) {
    const swarmStart = useRef<HTMLButtonElement | null>(null);
    const swarmStop = useRef<HTMLButtonElement | null>(null);
    const analyserStart = useRef<Record<number, HTMLButtonElement | null>>({});
    const analyserStop = useRef<Record<number, HTMLButtonElement | null>>({});

    const value: ControlRefs = { swarmStart, swarmStop, analyserStart, analyserStop };
    return <ControlRefsContext.Provider value={value}>{children}</ControlRefsContext.Provider>;
}

export default ControlRefsContext;
