import { createContext, useRef, type ReactNode } from 'react';

export interface ControlRefs {
	swarmStart: React.RefObject<HTMLButtonElement | null>;
	swarmStop: React.RefObject<HTMLButtonElement | null>;
	analyserStart: React.RefObject<Record<number, HTMLButtonElement | null>>;
	analyserStop: React.RefObject<Record<number, HTMLButtonElement | null>>;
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
