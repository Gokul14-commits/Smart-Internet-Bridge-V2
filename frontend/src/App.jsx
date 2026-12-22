import { useState, useEffect } from 'react'
import {
  Wifi, RadioTower, Smartphone, ShieldCheck,
  ArrowRight, Activity, Globe, Zap, X,
  LogOut, User, RefreshCw, Check, XCircle
} from 'lucide-react'
import api from './services/api'
import './App.css'

function App() {
  const [mode, setMode] = useState('')
  const [showAuth, setShowAuth] = useState(false)
  const [isRegister, setIsRegister] = useState(false)
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [user, setUser] = useState(null)

  const [hosts, setHosts] = useState([])
  const [myRequests, setMyRequests] = useState([])
  const [incoming, setIncoming] = useState([])
  const [deviceName, setDeviceName] = useState('')
  const [dashboardLoading, setDashboardLoading] = useState(false)
  const [actionMessage, setActionMessage] = useState('')
  const [actionError, setActionError] = useState('')

  const openAuth = (register = false) => {
    setIsRegister(register)
    setMessage('')
    setError('')
    setShowAuth(true)
  }

  const handleAuth = async (e) => {
    e.preventDefault()
    setLoading(true)
    setError('')
    setMessage('')

    try {
      if (isRegister) {
        await api.post('/auth/register', { name, email, password })
        setMessage('Registration successful! Please login.')
        setIsRegister(false)
        setPassword('')
      } else {
        const response = await api.post('/auth/login', { email, password })
        sessionStorage.setItem('access_token', response.data.token)

        const profile = await api.get('/users/me')
        setUser(profile.data)
        setShowAuth(false)
        setPassword('')
        setMessage('')
      }
    } catch (err) {
      sessionStorage.removeItem('access_token')
      setError(err.response?.data?.message || 'Something went wrong. Please try again.')
    } finally {
      setLoading(false)
    }
  }

  const logout = () => {
    sessionStorage.removeItem('access_token')
    setUser(null)
    setMode('')
    setHosts([])
    setMyRequests([])
    setIncoming([])
    setActionMessage('')
    setActionError('')
    setMessage('You have logged out successfully.')
  }

  const loadReceiverData = async () => {
    setDashboardLoading(true)
    setActionError('')

    try {
      const [hostResponse, requestResponse] = await Promise.all([
        api.get('/hosts/available'),
        api.get('/connection-requests/my-requests')
      ])

      setHosts(hostResponse.data)
      setMyRequests(requestResponse.data)
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to load Receiver data.')
    } finally {
      setDashboardLoading(false)
    }
  }

  const loadHostData = async () => {
    setDashboardLoading(true)
    setActionError('')

    try {
      const response = await api.get('/connection-requests/incoming')
      setIncoming(response.data)
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to load incoming requests.')
    } finally {
      setDashboardLoading(false)
    }
  }

  useEffect(() => {
    if (!user || !mode) return

    if (mode === 'receiver') {
      loadReceiverData()
    } else if (mode === 'host') {
      loadHostData()
    }
  }, [user, mode])

  const registerHost = async (e) => {
    e.preventDefault()
    setLoading(true)
    setActionMessage('')
    setActionError('')

    try {
      const response = await api.post('/hosts/register', { deviceName })
      setActionMessage(response.data.message || 'Host registered successfully.')
      setDeviceName('')
    } catch (err) {
      setActionError(err.response?.data?.message || 'Host registration failed.')
    } finally {
      setLoading(false)
    }
  }

  const sendConnectionRequest = async (hostId) => {
    setLoading(true)
    setActionMessage('')
    setActionError('')

    try {
      const response = await api.post('/connection-requests', { hostId })
      setActionMessage(response.data.message || 'Connection request sent.')
      await loadReceiverData()
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to send connection request.')
    } finally {
      setLoading(false)
    }
  }

  const decideRequest = async (requestId, decision) => {
    setLoading(true)
    setActionMessage('')
    setActionError('')

    try {
      const response = await api.put(
        `/connection-requests/${requestId}/decision`,
        { decision }
      )

      setActionMessage(response.data.message || `Request ${decision.toLowerCase()}.`)
      await loadHostData()
    } catch (err) {
      setActionError(err.response?.data?.message || 'Unable to update request.')
    } finally {
      setLoading(false)
    }
  }

  const statusClass = (status) => {
    if (status === 'ACCEPTED') return 'status-accepted'
    if (status === 'REJECTED') return 'status-rejected'
    return 'status-pending'
  }

  return (
    <div className="app">
      <header className="navbar">
        <div className="brand">
          <div className="brand-icon"><Wifi size={25} /></div>
          <span>Smart<span className="blue">Bridge</span></span>
        </div>

        {user ? (
          <div className="user-actions">
            <span><User size={17} /> {user.name}</span>
            <button className="login-btn" onClick={logout}>
              <LogOut size={16} /> Logout
            </button>
          </div>
        ) : (
          <button className="login-btn" onClick={() => openAuth(false)}>
            Login / Register
          </button>
        )}
      </header>

      <main>
        <section className="hero">
          <div className="status"><span /> INTERNET SHARING PLATFORM</div>
          <h1>Share Internet.<br /><span>Connect Anywhere.</span></h1>
          <p>Use one phone's internet connection on another phone, securely and easily.</p>
        </section>

        <section className="mode-section">
          <h2>How do you want to use SmartBridge?</h2>
          <p className="section-subtitle">Choose your connection mode to get started.</p>

          <div className="mode-grid">
            <button
              className={`mode-card host ${mode === 'host' ? 'selected' : ''}`}
              onClick={() => user ? setMode('host') : openAuth(false)}
            >
              <div className="mode-icon"><RadioTower size={32} /></div>
              <h3>Share Internet</h3>
              <p>Host Mode</p>
              <span className="description">Allow another phone to use your internet connection.</span>
              <span className="card-action">Become a Host <ArrowRight size={18} /></span>
            </button>

            <button
              className={`mode-card receiver ${mode === 'receiver' ? 'selected' : ''}`}
              onClick={() => user ? setMode('receiver') : openAuth(false)}
            >
              <div className="mode-icon"><Smartphone size={32} /></div>
              <h3>Get Internet</h3>
              <p>Receiver Mode</p>
              <span className="description">Connect to an available Host and use their internet.</span>
              <span className="card-action">Find a Host <ArrowRight size={18} /></span>
            </button>
          </div>

          {mode && (
            <div className="selection-message">
              <ShieldCheck size={20} />
              {mode === 'host' ? 'Host Dashboard' : 'Receiver Dashboard'}
            </div>
          )}

          {actionMessage && <div className="auth-success">{actionMessage}</div>}
          {actionError && <div className="auth-error">{actionError}</div>}

          {user && mode === 'receiver' && (
            <div className="bridge-dashboard">
              <div className="dashboard-heading">
                <div>
                  <h2>Find Available Hosts</h2>
                  <p>Choose a Host to request an internet connection.</p>
                </div>
                <button className="refresh-btn" onClick={loadReceiverData} disabled={dashboardLoading}>
                  <RefreshCw size={16} /> Refresh
                </button>
              </div>

              {dashboardLoading ? (
                <p className="empty-state">Loading Hosts...</p>
              ) : hosts.length === 0 ? (
                <p className="empty-state">No available Hosts found.</p>
              ) : (
                <div className="dashboard-list">
                  {hosts.map(host => {
                    const existing = myRequests.find(
                      request => request.hostId === host.hostId ||
                        (request.hostName === host.hostName &&
                         request.hostDevice === host.deviceName)
                    )

                    return (
                      <div className="dashboard-item" key={host.hostId}>
                        <div className="device-icon"><RadioTower size={23} /></div>
                        <div className="device-details">
                          <h3>{host.deviceName}</h3>
                          <p>Host: {host.hostName}</p>
                          <span className="status-accepted">AVAILABLE</span>
                        </div>
                        {existing ? (
                          <span className={`request-status ${statusClass(existing.status)}`}>
                            {existing.status}
                          </span>
                        ) : (
                          <button
                            className="connect-btn"
                            disabled={loading}
                            onClick={() => sendConnectionRequest(host.hostId)}
                          >
                            Connect <ArrowRight size={16} />
                          </button>
                        )}
                      </div>
                    )
                  })}
                </div>
              )}

              <div className="dashboard-heading requests-heading">
                <div>
                  <h2>My Connection Requests</h2>
                  <p>Track your Host connection requests.</p>
                </div>
              </div>

              {myRequests.length === 0 ? (
                <p className="empty-state">You have not sent any connection requests.</p>
              ) : (
                <div className="dashboard-list">
                  {myRequests.map(request => (
                    <div className="dashboard-item" key={request.requestId}>
                      <div className="device-icon"><Smartphone size={23} /></div>
                      <div className="device-details">
                        <h3>{request.hostDevice}</h3>
                        <p>Host: {request.hostName} · Request #{request.requestId}</p>
                      </div>
                      <span className={`request-status ${statusClass(request.status)}`}>
                        {request.status}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          {user && mode === 'host' && (
            <div className="bridge-dashboard">
              <h2>Host Dashboard</h2>
              <p>Register this device to make it available to Receivers.</p>

              <form className="host-register-form" onSubmit={registerHost}>
                <input
                  type="text"
                  placeholder="Enter device name"
                  value={deviceName}
                  onChange={e => setDeviceName(e.target.value)}
                  maxLength={100}
                  required
                />
                <button className="connect-btn" type="submit" disabled={loading}>
                  {loading ? 'Registering...' : 'Register Host'}
                </button>
              </form>

              <div className="dashboard-heading requests-heading">
                <div>
                  <h2>Incoming Requests</h2>
                  <p>Accept or reject Receiver connection requests.</p>
                </div>
                <button className="refresh-btn" onClick={loadHostData} disabled={dashboardLoading}>
                  <RefreshCw size={16} /> Refresh
                </button>
              </div>

              {dashboardLoading ? (
                <p className="empty-state">Loading requests...</p>
              ) : incoming.length === 0 ? (
                <p className="empty-state">No incoming requests yet.</p>
              ) : (
                <div className="dashboard-list">
                  {incoming.map(request => (
                    <div className="dashboard-item" key={request.requestId}>
                      <div className="device-icon"><Smartphone size={23} /></div>
                      <div className="device-details">
                        <h3>{request.receiverName}</h3>
                        <p>{request.receiverEmail}</p>
                        <p>{request.hostDevice} · Request #{request.requestId}</p>
                      </div>
                      <span className={`request-status ${statusClass(request.status)}`}>
                        {request.status}
                      </span>
                      {request.status === 'PENDING' && (
                        <div className="decision-actions">
                          <button
                            className="accept-btn"
                            disabled={loading}
                            onClick={() => decideRequest(request.requestId, 'ACCEPTED')}
                          >
                            <Check size={16} /> Accept
                          </button>
                          <button
                            className="reject-btn"
                            disabled={loading}
                            onClick={() => decideRequest(request.requestId, 'REJECTED')}
                          >
                            <XCircle size={16} /> Reject
                          </button>
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          {message && !showAuth && <div className="auth-success">{message}</div>}
        </section>

        <section className="features">
          <div><Globe /><h4>Connect Anywhere</h4><p>Designed for phones on different networks.</p></div>
          <div><ShieldCheck /><h4>Secure Connection</h4><p>Secure authentication and connection flow.</p></div>
          <div><Zap /><h4>Easy to Use</h4><p>Simple steps to share or receive internet.</p></div>
          <div><Activity /><h4>Live Monitoring</h4><p>Track connection status and data usage.</p></div>
        </section>
      </main>

      <footer>© 2026 SmartBridge. Built for simple internet sharing.</footer>

      {showAuth && (
        <div className="auth-overlay" onClick={() => setShowAuth(false)}>
          <div className="auth-modal" onClick={e => e.stopPropagation()}>
            <button className="auth-close" onClick={() => setShowAuth(false)}>
              <X size={21} />
            </button>

            <div className="auth-logo"><Wifi size={27} /></div>
            <h2>{isRegister ? 'Create Account' : 'Welcome Back'}</h2>
            <p>{isRegister ? 'Register to get started with SmartBridge.' : 'Login to continue to SmartBridge.'}</p>

            <form onSubmit={handleAuth}>
              {isRegister && (
                <input
                  type="text"
                  placeholder="Full name"
                  value={name}
                  onChange={e => setName(e.target.value)}
                  maxLength={100}
                  required
                />
              )}

              <input
                type="email"
                placeholder="Email address"
                value={email}
                onChange={e => setEmail(e.target.value)}
                required
              />

              <input
                type="password"
                placeholder="Password (minimum 8 characters)"
                value={password}
                onChange={e => setPassword(e.target.value)}
                minLength={8}
                maxLength={72}
                required
              />

              {error && <div className="auth-error">{error}</div>}
              {message && <div className="auth-success">{message}</div>}

              <button className="auth-submit" type="submit" disabled={loading}>
                {loading ? 'Please wait...' : isRegister ? 'Create Account' : 'Login'}
              </button>
            </form>

            <div className="auth-switch">
              {isRegister ? 'Already have an account?' : "Don't have an account?"}
              <button onClick={() => {
                setIsRegister(!isRegister)
                setError('')
                setMessage('')
              }}>
                {isRegister ? 'Login' : 'Register'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  )
}

export default App
