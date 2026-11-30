# Uso: docker build -f apps/Dockerfile --build-arg APP=admin --build-arg PORT=3002 --build-arg NEXT_PUBLIC_API_URL=... apps/admin
ARG APP=admin
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
ARG NEXT_PUBLIC_API_URL
ENV NEXT_PUBLIC_API_URL=$NEXT_PUBLIC_API_URL NEXT_TELEMETRY_DISABLED=1
RUN npm run build

FROM node:22-alpine
WORKDIR /app
ARG PORT=3000
ENV NODE_ENV=production PORT=$PORT HOSTNAME=0.0.0.0
COPY --from=build /app/.next/standalone ./
COPY --from=build /app/.next/static ./.next/static
COPY --from=build /app/public ./public
USER node
EXPOSE $PORT
CMD ["node","server.js"]
