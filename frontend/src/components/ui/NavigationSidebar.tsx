import { NavLink } from 'react-router-dom';

// ──────────────────────────────────────────────────────────────────────────────
//  Shared Constants
// ──────────────────────────────────────────────────────────────────────────────
export default function NavigationSidebar() {
        return (
                <aside className="w-full border-b bg-card/40 p-4 space-y-6">
			<h2 className="text-lg font-semibold">Navigation</h2>
			<nav className="flex flex-col gap-2">
				{[
					{ to: '/', label: 'Dashboard' },
					{ to: '/add-analyser', label: 'Add Analyser' },
				].map(({ to, label }) => (
					<NavLink
						key={to}
						to={to}
						className={({ isActive }) =>
							`px-3 py-2 rounded-lg text-sm transition-colors ${
								isActive ? 'bg-primary/10 font-semibold' : 'hover:bg-muted hover:text-foreground'
							}`
						}
					>
						{label}
					</NavLink>
				))}
			</nav>
		</aside>
	);
}
