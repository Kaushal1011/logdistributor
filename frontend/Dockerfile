FROM node:20-alpine

# ➊ Install pnpm globally
RUN npm i -g pnpm

# ➋ Set working directory
WORKDIR /fe

# ➌ Copy only deps-related files first (for better caching)
COPY package.json  /fe

# ➍ Install dependencies (including vite)
RUN pnpm install


# ➎ Copy the rest of the app source code
COPY . /fe

# ➏ Expose dev server port
EXPOSE 5173

CMD ["pnpm", "dev", "--host", "0.0.0.0"]