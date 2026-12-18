import React from "react";
import ReactDOM from "react-dom/client";
import { App } from "./App";
import { t } from "./lib/i18n";
import "./index.css";

// Keep the document aligned while Radix gives the overlay the whole window.
// clientWidth misses the reserved gutter on short pages.
const viewportProbe = document.createElement("div");
viewportProbe.style.cssText = "position:fixed;inset:0;visibility:hidden;pointer-events:none";
document.body.append(viewportProbe);
function measureGutter() {
  if (document.body.hasAttribute("data-scroll-locked")) return;
  const width = window.innerWidth - viewportProbe.getBoundingClientRect().width;
  document.documentElement.style.setProperty("--gutter", `${Math.max(0, Math.round(width))}px`);
}
measureGutter();
new ResizeObserver(measureGutter).observe(viewportProbe);
window.addEventListener("resize", measureGutter);

class ErrorBoundary extends React.Component<{ children: React.ReactNode }, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() {
    return this.state.failed ? <main className="shell"><h1>{t("Something went wrong")}</h1><p>{t("Reload the dashboard. Your stored device identity will be kept.")}</p><button onClick={() => location.reload()}>{t("Reload")}</button></main> : this.props.children;
  }
}
ReactDOM.createRoot(document.getElementById("root")!).render(<React.StrictMode><ErrorBoundary><App /></ErrorBoundary></React.StrictMode>);
