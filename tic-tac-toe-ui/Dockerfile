FROM node:22-alpine AS build
WORKDIR /app

# Copy package files and install dependencies
COPY package*.json ./
RUN npm install

# Copy source code and build the application
COPY . .
RUN npm run build

# Use standard nginx:alpine image
FROM nginx:alpine

# Best practice: avoid running as root if possible, but standard nginx:alpine requires root for the master process
# We'll ensure the static files are owned by the nginx user
COPY --from=build --chown=nginx:nginx /app/dist /usr/share/nginx/html

EXPOSE 80

# Use exec form
CMD ["nginx", "-g", "daemon off;"]
