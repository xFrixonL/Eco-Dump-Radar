import React, { useEffect, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  LocateFixed,
  LogOut,
  MapPin,
  PlusCircle,
  Radar,
  RefreshCw,
  ShieldCheck,
  Trash2,
} from 'lucide-react';
import { authApi, reportsApi } from './services/api';
import type { AuthUser, ReportSeverity, Role, WasteReport } from './types/api';

const STORAGE_KEY = 'edr_auth_session';

const SEVERITY_BADGE: Record<ReportSeverity, string> = {
  LOW: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  MEDIUM: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  HIGH: 'bg-orange-500/15 text-orange-300 border-orange-500/30',
  CRITICAL: 'bg-rose-500/15 text-rose-300 border-rose-500/30',
};

export function App() {
  const [user, setUser] = useState<AuthUser | null>(() => {
    const saved = localStorage.getItem(STORAGE_KEY);
    return saved ? JSON.parse(saved) : null;
  });

  // Auth state
  const [authMode, setAuthMode] = useState<'login' | 'register'>('login');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('frixon@ecodumpradar.com');
  const [password, setPassword] = useState('Password123!');
  const [role, setRole] = useState<Role>('CITIZEN');
  const [authLoading, setAuthLoading] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);

  // Reports state
  const [reports, setReports] = useState<WasteReport[]>([]);
  const [loadingReports, setLoadingReports] = useState(false);
  const [latitude, setLatitude] = useState('-0.1807');
  const [longitude, setLongitude] = useState('-78.4678');
  const [addressReference, setAddressReference] = useState('');
  const [description, setDescription] = useState('');
  const [severity, setSeverity] = useState<ReportSeverity>('HIGH');
  const [submitting, setSubmitting] = useState(false);
  const [banner, setBanner] = useState<{ type: 'ok' | 'err'; text: string } | null>(null);

  const fetchReports = async (token: string) => {
    setLoadingReports(true);
    try {
      const data = await reportsApi.getAll(token);
      setReports(data);
    } catch (err) {
      setBanner({
        type: 'err',
        text: err instanceof Error ? err.message : 'Could not fetch reports',
      });
    } finally {
      setLoadingReports(false);
    }
  };

  useEffect(() => {
    if (user?.accessToken) {
      fetchReports(user.accessToken);
    }
  }, [user]);

  const handleAuthSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setAuthError(null);
    setAuthLoading(true);
    try {
      const session =
        authMode === 'login'
          ? await authApi.login(email, password)
          : await authApi.register(fullName, email, password, role);

      localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
      setUser(session);
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : 'Authentication failed');
    } finally {
      setAuthLoading(false);
    }
  };

  const handleLogout = () => {
    localStorage.removeItem(STORAGE_KEY);
    setUser(null);
    setReports([]);
  };

  const handleUseCurrentLocation = () => {
    if (!navigator.geolocation) {
      setBanner({ type: 'err', text: 'Geolocation is not supported by your browser' });
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLatitude(pos.coords.latitude.toFixed(6));
        setLongitude(pos.coords.longitude.toFixed(6));
        setBanner({ type: 'ok', text: 'GPS coordinates updated from browser sensor' });
      },
      () => {
        setBanner({ type: 'err', text: 'Unable to retrieve GPS coordinates; using Quito default' });
      }
    );
  };

  const handleCreateReport = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!user) return;
    setSubmitting(true);
    setBanner(null);

    try {
      const created = await reportsApi.create(user.accessToken, {
        latitude: parseFloat(latitude),
        longitude: parseFloat(longitude),
        addressReference,
        description,
        severity,
      });
      setReports((prev) => [created, ...prev]);
      setAddressReference('');
      setDescription('');
      setBanner({
        type: 'ok',
        text: `Report ${created.id.slice(0, 8)} saved via Transactional Outbox and dispatched to RabbitMQ / n8n`,
      });
    } catch (err) {
      setBanner({
        type: 'err',
        text: err instanceof Error ? err.message : 'Failed to submit report',
      });
    } finally {
      setSubmitting(false);
    }
  };

  if (!user) {
    return (
      <div className="min-h-screen bg-slate-950 text-slate-100 flex items-center justify-center p-4">
        <div className="w-full max-w-md bg-slate-900 border border-slate-800 rounded-2xl p-8 shadow-2xl">
          <div className="flex items-center gap-3 mb-6">
            <div className="p-2.5 rounded-xl bg-emerald-500/15 border border-emerald-500/30 text-emerald-400">
              <Radar className="w-7 h-7" />
            </div>
            <div>
              <h1 className="text-xl font-bold tracking-tight">Eco-Dump Radar</h1>
              <p className="text-xs text-slate-400">Municipal Waste Intelligence Platform</p>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-1 p-1 bg-slate-950 rounded-xl mb-6 border border-slate-800">
            <button
              type="button"
              onClick={() => setAuthMode('login')}
              className={`py-2 text-sm font-medium rounded-lg transition ${
                authMode === 'login'
                  ? 'bg-emerald-600 text-white'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              Sign In
            </button>
            <button
              type="button"
              onClick={() => setAuthMode('register')}
              className={`py-2 text-sm font-medium rounded-lg transition ${
                authMode === 'register'
                  ? 'bg-emerald-600 text-white'
                  : 'text-slate-400 hover:text-white'
              }`}
            >
              Create Account
            </button>
          </div>

          {authError && (
            <div className="mb-4 p-3 rounded-xl bg-rose-500/15 border border-rose-500/30 text-rose-300 text-sm">
              {authError}
            </div>
          )}

          <form onSubmit={handleAuthSubmit} className="space-y-4">
            {authMode === 'register' && (
              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">
                  Full Name
                </label>
                <input
                  type="text"
                  required
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  placeholder="Frixon Luna"
                  className="w-full px-3.5 py-2.5 rounded-xl bg-slate-950 border border-slate-800 text-sm focus:outline-none focus:border-emerald-500"
                />
              </div>
            )}

            <div>
              <label className="block text-xs font-medium text-slate-300 mb-1">
                Email Address
              </label>
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl bg-slate-950 border border-slate-800 text-sm focus:outline-none focus:border-emerald-500"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-300 mb-1">
                Password
              </label>
              <input
                type="password"
                required
                minLength={8}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl bg-slate-950 border border-slate-800 text-sm focus:outline-none focus:border-emerald-500"
              />
            </div>

            {authMode === 'register' && (
              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">
                  Platform Role
                </label>
                <select
                  value={role}
                  onChange={(e) => setRole(e.target.value as Role)}
                  className="w-full px-3.5 py-2.5 rounded-xl bg-slate-950 border border-slate-800 text-sm focus:outline-none focus:border-emerald-500"
                >
                  <option value="CITIZEN">Citizen Reporter</option>
                  <option value="FIELD_OPERATOR">Municipal Field Operator</option>
                  <option value="MUNICIPAL_ADMIN">Municipal Administrator</option>
                </select>
              </div>
            )}

            <button
              type="submit"
              disabled={authLoading}
              className="w-full py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 disabled:opacity-50 font-semibold text-sm transition cursor-pointer"
            >
              {authLoading
                ? 'Authenticating via Gateway...'
                : authMode === 'login'
                ? 'Sign In to Radar'
                : 'Register & Trigger n8n Onboarding'}
            </button>
          </form>
        </div>
      </div>
    );
  }

  const criticalCount = reports.filter(
    (r) => r.severity === 'CRITICAL' || r.severity === 'HIGH'
  ).length;

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100">
      {/* Top Navbar */}
      <header className="border-b border-slate-800 bg-slate-900/80 backdrop-blur sticky top-0 z-10">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="p-2 rounded-lg bg-emerald-500/15 border border-emerald-500/30 text-emerald-400">
              <Radar className="w-5 h-5" />
            </div>
            <div>
              <span className="font-bold tracking-tight">Eco-Dump Radar</span>
              <span className="ml-2 text-xs px-2 py-0.5 rounded-full bg-slate-800 text-emerald-400 border border-slate-700">
                API Gateway :9000
              </span>
            </div>
          </div>

          <div className="flex items-center gap-4">
            <div className="text-right hidden sm:block">
              <p className="text-sm font-medium">{user.fullName}</p>
              <p className="text-xs text-slate-400 flex items-center justify-end gap-1">
                <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />
                {user.role}
              </p>
            </div>
            <button
              onClick={handleLogout}
              className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-xs font-medium transition cursor-pointer"
            >
              <LogOut className="w-3.5 h-3.5" />
              Logout
            </button>
          </div>
        </div>
      </header>

      <main className="max-w-7xl mx-auto px-4 sm:px-6 py-8 space-y-6">
        {/* KPI Cards */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5">
            <p className="text-xs text-slate-400 uppercase tracking-wider">Total Reports</p>
            <p className="text-3xl font-bold mt-1">{reports.length}</p>
          </div>
          <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5">
            <p className="text-xs text-slate-400 uppercase tracking-wider">High / Critical Alerts</p>
            <p className="text-3xl font-bold text-rose-400 mt-1">{criticalCount}</p>
          </div>
          <div className="bg-slate-900 border border-slate-800 rounded-2xl p-5">
            <p className="text-xs text-slate-400 uppercase tracking-wider">Outbox & n8n Pipeline</p>
            <p className="text-sm font-semibold text-emerald-400 mt-2 flex items-center gap-1.5">
              <CheckCircle2 className="w-4 h-4" />
              Connected to RabbitMQ Exchange
            </p>
          </div>
        </div>

        {banner && (
          <div
            className={`p-4 rounded-xl border text-sm flex items-center justify-between ${
              banner.type === 'ok'
                ? 'bg-emerald-500/15 border-emerald-500/30 text-emerald-300'
                : 'bg-rose-500/15 border-rose-500/30 text-rose-300'
            }`}
          >
            <span>{banner.text}</span>
            <button onClick={() => setBanner(null)} className="text-xs underline ml-4">
              Dismiss
            </button>
          </div>
        )}

        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Report Submission Form */}
          <section className="lg:col-span-5 bg-slate-900 border border-slate-800 rounded-2xl p-6 h-fit">
            <div className="flex items-center justify-between mb-5">
              <h2 className="text-lg font-semibold flex items-center gap-2">
                <PlusCircle className="w-5 h-5 text-emerald-400" />
                Submit Waste Report
              </h2>
              <button
                type="button"
                onClick={handleUseCurrentLocation}
                className="flex items-center gap-1 text-xs px-2.5 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-emerald-400 transition cursor-pointer"
              >
                <LocateFixed className="w-3.5 h-3.5" />
                Use GPS
              </button>
            </div>

            <form onSubmit={handleCreateReport} className="space-y-4">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs text-slate-400 mb-1">Latitude</label>
                  <input
                    type="number"
                    step="any"
                    required
                    value={latitude}
                    onChange={(e) => setLatitude(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs text-slate-400 mb-1">Longitude</label>
                  <input
                    type="number"
                    step="any"
                    required
                    value={longitude}
                    onChange={(e) => setLongitude(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-sm"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs text-slate-400 mb-1">Address / Sector Reference</label>
                <input
                  type="text"
                  required
                  value={addressReference}
                  onChange={(e) => setAddressReference(e.target.value)}
                  placeholder="e.g. Av. Amazonas y Naciones Unidas, Quito"
                  className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-sm"
                />
              </div>

              <div>
                <label className="block text-xs text-slate-400 mb-1">Severity Level</label>
                <select
                  value={severity}
                  onChange={(e) => setSeverity(e.target.value as ReportSeverity)}
                  className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-sm"
                >
                  <option value="LOW">LOW - Minor litter</option>
                  <option value="MEDIUM">MEDIUM - Uncollected bags</option>
                  <option value="HIGH">HIGH - Illegal dump site (Triggers n8n Alert)</option>
                  <option value="CRITICAL">CRITICAL - Hazardous / Bio-waste (Urgent Dispatch)</option>
                </select>
              </div>

              <div>
                <label className="block text-xs text-slate-400 mb-1">Incident Description</label>
                <textarea
                  rows={3}
                  required
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Describe waste type, volume and environmental risk..."
                  className="w-full px-3 py-2 rounded-xl bg-slate-950 border border-slate-800 text-sm"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="w-full py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 disabled:opacity-50 font-semibold text-sm transition cursor-pointer"
              >
                {submitting ? 'Publishing Event...' : 'Submit Report to Outbox'}
              </button>
            </form>
          </section>

          {/* Live Incident Feed */}
          <section className="lg:col-span-7 bg-slate-900 border border-slate-800 rounded-2xl p-6">
            <div className="flex items-center justify-between mb-5">
              <h2 className="text-lg font-semibold flex items-center gap-2">
                <Trash2 className="w-5 h-5 text-emerald-400" />
                Live Municipal Incident Feed
              </h2>
              <button
                onClick={() => fetchReports(user.accessToken)}
                className="flex items-center gap-1.5 text-xs px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 transition cursor-pointer"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${loadingReports ? 'animate-spin' : ''}`} />
                Refresh
              </button>
            </div>

            {reports.length === 0 ? (
              <div className="text-center py-12 text-slate-500 text-sm border border-dashed border-slate-800 rounded-xl">
                No waste reports recorded yet. Submit the first report on the left.
              </div>
            ) : (
              <div className="space-y-3 max-h-[540px] overflow-y-auto pr-1">
                {reports.map((report) => (
                  <div
                    key={report.id}
                    className="p-4 rounded-xl bg-slate-950 border border-slate-800 hover:border-slate-700 transition"
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <div className="flex items-center gap-2">
                          <span
                            className={`text-xs font-semibold px-2.5 py-0.5 rounded-full border ${
                              SEVERITY_BADGE[report.severity]
                            }`}
                          >
                            {report.severity}
                          </span>
                          <span className="text-xs text-slate-400 font-mono">
                            #{report.id.slice(0, 8)}
                          </span>
                        </div>
                        <h3 className="font-medium text-sm mt-2 flex items-center gap-1.5">
                          <MapPin className="w-4 h-4 text-emerald-400 shrink-0" />
                          {report.addressReference}
                        </h3>
                        <p className="text-xs text-slate-300 mt-1">{report.description}</p>
                      </div>

                      {(report.severity === 'CRITICAL' || report.severity === 'HIGH') && (
                        <span className="flex items-center gap-1 text-xs text-rose-400 shrink-0">
                          <AlertTriangle className="w-4 h-4" />
                          n8n Alert
                        </span>
                      )}
                    </div>

                    <div className="mt-3 pt-3 border-t border-slate-900 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500">
                      <span>Reporter: {report.reporterEmail}</span>
                      <span>
                        GPS: {report.latitude.toFixed(4)}, {report.longitude.toFixed(4)}
                      </span>
                      <span>{new Date(report.createdAt).toLocaleString()}</span>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>
      </main>
    </div>
  );
}

export default App;