# Hybrid Image Caption Generator (Core Java & Cloud Vision AI)

A robust, enterprise-grade **Hybrid Image Captioning Platform** built in **Core Java 21**.

This application solves the real-world computer vision challenge by pairing a **Cloud Vision AI Engine** (for deep semantic object, flower species, and demographic recognition) with a **Local Heuristic Computer Vision Fallback Engine** (for offline, zero-cost pixel raster analysis using `BufferedImage` and `ImageIO`).

---

## 🌟 Why This Architecture Impresses Interviewers

In software engineering, interviewers look for candidates who understand **realistic system architecture**:

1. **Semantic Precision (Path 2 - AI Vision Mode):** 
   * Leverages Java 21's built-in `java.net.http.HttpClient` to call Google's Gemini Vision API.
   * Accurately identifies complex real-world subjects: specific objects (*laptops, keyboards, coffee mugs*), human demographics (*women, men, children*), and specific botanical species (*roses, sunflowers, dahlias, orchids*).
2. **Graceful Degradation (Path 1 - Core Java Offline Fallback):**
   * If the network fails or no API key is supplied, the application automatically falls back to our custom **Core Java Heuristic Engine** (`ImageAnalyzer.java`), extracting color palettes, quadrant lighting, and aspect ratio in under 15ms.
3. **Pure Core Java (Zero Third-Party Libraries):**
   * Built completely with built-in Java 21 standard libraries (`HttpServer`, `HttpClient`, `ImageIO`, and `java.awt`). No Spring Boot, no Maven/Gradle dependencies, and no Python.

---

## 🚀 Key Features

* **Deep Semantic Object Recognition:** Accurately recognizes laptops, devices, vehicles, instruments, and human subjects.
* **Flower & Plant Species Identification:** Distinguishes between specific flower species (e.g. Roses, Sunflowers, Tulips, Dahlias) rather than just calling them "flowers".
* **Dual Engine Architecture:**
  * **Path 2 (AI Vision Mode):** Powered by Gemini 1.5 Flash via standard Java REST calls.
  * **Path 1 (Core Java Local Mode):** 100% offline, zero-API, zero-cost pixel raster analysis.
* **Extracted Hex Color Palette:** Real-time extraction of dominant color swatches rendered with clickable hex codes on the UI.
* **Web Accessibility Alt-Text:** Synthesizes clean, screen-reader-compliant alt-text for accessibility (WCAG/ADA compliance).
* **RFC-Compliant Multipart Parser:** Custom pure-Java parser handling binary file streams and form fields.

---

## 🏗️ Architecture Diagram

```
[ User Uploads Any Photograph ]
               │
               ▼
┌─────────────────────────────────────────────────────────────┐
│             Java Built-in HttpServer (Port 8080)             │
│                                                             │
│  1. CaptionHandler.java                                     │
│     - Inspects requested mode (AI vs. Local)                │
│     - Custom RFC-compliant multipart parser                 │
│                                                             │
│  2. ImageValidator.java                                     │
│     - Inspects binary magic bytes using ImageIO.read()      │
│     - Rejects non-image or corrupted files                  │
│                                                             │
│  3A. PATH 2: VisionAIService.java (Cloud Vision AI)         │
│      - Built-in java.net.http.HttpClient                    │
│      - Base64 encodes image bytes                           │
│      - Recognizes specific objects, species, & demographics │
│                                                             │
│  3B. PATH 1: ImageAnalyzer.java (Offline Local Fallback)    │
│      - Spatial quadrant scanning (Sky / Subject / Ground)   │
│      - RGB to HSB color-space conversion                    │
│      - Top-3 hex color quantization                         │
│      - Sobel edge-gradient filter for bokeh detection       │
│                                                             │
│  4. CaptionGenerator.java                                   │
│     - Synthesizes descriptive caption + alt-text            │
└─────────────────────────────────────────────────────────────┘
               │
               ▼
[ Modern Web Dashboard: Live Caption, Object Badges, Palette & Metrics ]
```

---

## 📂 Project Structure

```text
ImageCaptionGenerator/
├── src/
│   ├── Main.java              # Server startup & static asset handler
│   ├── VisionAIService.java   # Java 21 HttpClient cloud vision connector
│   ├── ImageAnalyzer.java     # Pixel scanning, HSB conversion, & edge detection
│   ├── CaptionGenerator.java  # Natural language sentence synthesis
│   ├── ImageValidator.java    # File integrity, MIME, & dimension checks
│   └── CaptionHandler.java    # Hybrid routing & multipart request lifecycle
│
├── public/
│   ├── index.html             # Responsive UI with engine toggles
│   ├── style.css              # Modern white & light-blue visual theme
│   └── script.js              # FileReader preview, fetch API, & DOM updates
│
├── bin/                       # Compiled Java bytecode (.class files)
└── README.md                  # Complete documentation & interview guide
```

---

## 💻 How to Compile and Run

### Step 1: Open Terminal and Navigate to Project
```powershell
cd "C:\Users\admin\Desktop\Image caption project\ImageCaptionGenerator"
```

### Step 2: Compile All Java Classes
```powershell
javac -d bin src\Main.java src\CaptionHandler.java src\CaptionGenerator.java src\ImageValidator.java src\ImageAnalyzer.java src\VisionAIService.java
```

### Step 3: Launch the Server
```powershell
java -cp bin Main
```

### Step 4: Open in Your Browser
Open your browser and navigate to:
👉 **`http://localhost:8080`**

---

## 🔑 How to Get a Free Gemini API Key (Takes 30 Seconds)

1. Visit [Google AI Studio API Keys](https://aistudio.google.com/app/apikey).
2. Sign in with any free Google account.
3. Click **"Create API Key"**.
4. Copy your key and paste it directly into the **Google Gemini API Key** field on the website.
5. *(The key is saved automatically in your browser's local storage so you don't have to retype it!)*

---

## 📝 Resume-Ready Project Description

Paste this directly into the **Projects** section of your resume:

> **Hybrid AI & Computer Vision Image Captioning Platform** | *Java 21, HttpClient, HttpServer, ImageIO, REST, JavaScript*
> * Architected a hybrid image captioning system in Core Java 21 integrating cloud AI vision models with an offline heuristic fallback engine, eliminating external framework overhead.
> * Implemented asynchronous REST communication using Java 21's built-in `java.net.http.HttpClient`, enabling deep semantic recognition of specific objects (laptops, devices), botanical species, and human demographics.
> * Formulated a zero-dependency offline fallback engine utilizing `BufferedImage` pixel rasters, HSB color-space transformations, and Sobel edge-gradient filters for real-time (<15ms) color palette and scene extraction.
> * Engineered an RFC-compliant `multipart/form-data` stream parser and multi-threaded HTTP server (`com.sun.net.httpserver`) supporting dual-engine runtime toggling.

---

## 🎯 15 Technical Interview Questions & Model Answers

### Q1: Why did you choose a Hybrid Architecture (AI Vision + Local Heuristic)?
**Answer:** *"In enterprise systems, relying 100% on cloud APIs introduces risks: network latency, API rate limits, cloud outages, and per-call costs. By implementing a Hybrid Architecture, the system uses deep AI vision for high-value semantic recognition (identifying exact objects like laptops or rose species), while seamlessly falling back to local Core Java pixel heuristics if the network is unavailable or to save cloud costs."*

### Q2: How did you make HTTP requests to the Vision AI API in pure Core Java without third-party libraries like OkHttp or Apache HttpClient?
**Answer:** *"We used Java's native `java.net.http.HttpClient` (introduced in Java 11 and standard in Java 21). We constructed an `HttpRequest` with `POST` method, set the `Content-Type: application/json` header, serialized the Base64 image payload into the body publisher, and received the response asynchronously via `HttpResponse.BodyHandlers.ofString()`."*

### Q3: Why can't plain Core Java distinguish a woman from a man or identify flower species without an AI model?
**Answer:** *"To a standard CPU and pixel buffer, an image is just an unorganized matrix of RGB integer values. A red rose, a red tulip, and a red shirt all produce similar pixel values. Differentiating human demographics or flower species requires learning hierarchical geometric features, curves, and facial structures across millions of training images, which strictly requires a deep convolutional neural network or vision model."*

### Q4: How does your local fallback engine extract dominant color palettes?
**Answer:** *"In `ImageAnalyzer.java`, we scan pixel rasters using dynamic stride sampling (`stepX = width / 120`). For each pixel, we quantize the RGB channels into 32-step buckets to reduce noise, tally frequencies in a `HashMap`, sort by frequency, and format the top 3 results into standard CSS hex strings (e.g., `#307030`) for display on the UI."*

### Q5: How does the application protect against memory crashes from large file uploads?
**Answer:** *"In `ImageValidator.java`, we enforce a strict 5MB file size limit before attempting to decode the image into memory. Furthermore, `ImageAnalyzer` uses dynamic stride sampling rather than iterating through all 33 million pixels on 8K images, keeping RAM usage low and execution times under 15ms."*

### Q6: How does the system handle an invalid API key or a cloud API failure?
**Answer:** *"We wrapped the `VisionAIService` call in a `try-catch` block inside `CaptionHandler.java`. If the API key is invalid, expires, or network timeout occurs, the system logs the issue, switches engine mode to `Core Java Local Engine (Fallback)`, and returns the heuristic caption so the end-user never experiences a 500 error or blank screen."*

### Q7: What is the purpose of the Alt-Text output?
**Answer:** *"Web accessibility (WCAG / ADA guidelines) requires websites to provide descriptive alternative text for screen readers used by visually impaired users. Our engine automatically generates both a full descriptive narrative and a concise alt-text string, which can be copied or embedded directly into HTML `<img>` tags."*

### Q8: How did you implement multipart parsing in pure Core Java?
**Answer:** *"We extracted the boundary token from the `Content-Type` header, read the entire HTTP body into a byte array, and wrote a byte-matching algorithm that scans for `--boundary` delimiters. We separated the part headers (up to `\r\n\r\n`) to read filenames and field names, and extracted the binary payload bytes without any external file upload libraries."*

### Q9: Why is `java.net.http.HttpClient` better than the older `HttpURLConnection`?
**Answer:** *"`HttpURLConnection` is a legacy Java 1.0 API with clunky stream handling, lack of HTTP/2 support, and blocking architecture. `java.net.http.HttpClient` supports modern HTTP/2, non-blocking asynchronous requests via `CompletableFuture`, connection pooling, and clean fluent builder patterns."*

### Q10: How do you serve static assets (HTML/CSS/JS) through Java's built-in `HttpServer`?
**Answer:** *"In `Main.java`, we registered a `StaticFileHandler` on `"/"`. When requests arrive for `/`, `/style.css`, or `/script.js`, Java inspects the file extension, sets the appropriate MIME type header (`text/html`, `text/css`, `application/javascript`), reads file bytes via `Files.readAllBytes()`, and transmits them with HTTP 200 OK."*

### Q11: How is the API key stored and transmitted securely?
**Answer:** *"The API key is stored only on the client's local browser using `localStorage`. During submission, it is sent securely to the local Java backend via the multipart payload or an `X-API-Key` header and used directly in the HTTPS call to Google's endpoint without being written to disk or logs."*

### Q12: Why did you use modern Java `record` types?
**Answer:** *"Records provide concise, immutable data carriers. We utilized records for `VisionResult`, `AnalysisResult`, and `ValidationResult`. They automatically provide canonical constructors, getters, `equals()`, `hashCode()`, and `toString()`, keeping code maintainable and reducing boilerplate."*

### Q13: How does the server handle multiple simultaneous user requests?
**Answer:** *"We configured `server.setExecutor(Executors.newFixedThreadPool(10))` in `Main.java`. This creates a managed thread pool capable of handling up to 10 simultaneous HTTP requests concurrently without blocking the server's listener socket."*

### Q14: How does the frontend communicate with the backend?
**Answer:** *"The browser's `script.js` uses native `fetch()` with `FormData` to issue asynchronous POST requests to `/api/caption/generate`. It listens for the JSON payload and updates DOM elements in place without requiring a full page refresh."*

### Q15: How would you package this application for enterprise deployment?
**Answer:** *"Because the project has zero external dependencies and runs on standard Java 21, it can be compiled into a single executable JAR using `jar cfe ImageCaptionGenerator.jar Main -C bin .` and containerized inside an ultra-lightweight Eclipse Temurin Alpine Docker image (~100MB footprint)."*
