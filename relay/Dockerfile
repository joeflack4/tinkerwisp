# Build context is relay/, so that `gcloud run deploy --source relay` works.
FROM node:22-slim AS build
WORKDIR /app
COPY package.json package-lock.json tsconfig.json ./
RUN npm ci
COPY src ./src
COPY vendor ./vendor
RUN npm run build && npm prune --omit=dev

FROM node:22-slim
ENV NODE_ENV=production
WORKDIR /app
COPY --from=build /app/node_modules ./node_modules
COPY --from=build /app/dist ./dist
COPY package.json catalogue.json ./
COPY vendor/effects/NOTICE ./vendor/effects/NOTICE
USER node
EXPOSE 8080
CMD ["node", "dist/src/main.js"]
