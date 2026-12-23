import type { NextConfig } from "next";

const backendUrl = (process.env.BACKEND_URL?.trim() || "http://127.0.0.1:8080")
  .replace(/\/+$/, "");

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,

  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${backendUrl}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;
