/**
 * Hybrid Image Caption Generator - Frontend Script
 * 
 * Supports:
 * - Path 2: AI Vision Mode (Gemini 1.5 Flash via Java backend)
 * - Path 1: Core Java Local Offline Mode (Pixel analysis fallback)
 */

document.addEventListener("DOMContentLoaded", () => {
    // DOM Elements
    const dropzone = document.getElementById("dropzone");
    const imageInput = document.getElementById("imageInput");
    const dropzonePrompt = document.getElementById("dropzonePrompt");
    const previewWrapper = document.getElementById("previewWrapper");
    const imagePreview = document.getElementById("imagePreview");
    const removeImageBtn = document.getElementById("removeImageBtn");
    const fileDetails = document.getElementById("fileDetails");
    const fileNameDisplay = document.getElementById("fileName");
    const fileSizeDisplay = document.getElementById("fileSize");

    const captionForm = document.getElementById("captionForm");
    const engineModeRadios = document.querySelectorAll('input[name="engineMode"]');
    const modeAiLabel = document.getElementById("modeAiLabel");
    const modeLocalLabel = document.getElementById("modeLocalLabel");
    const apiKeyGroup = document.getElementById("apiKeyGroup");
    const apiKeyInput = document.getElementById("apiKeyInput");
    const tagGroup = document.getElementById("tagGroup");
    const tagInput = document.getElementById("tagInput");
    const generateBtn = document.getElementById("generateBtn");
    const clearBtn = document.getElementById("clearBtn");

    const alertBanner = document.getElementById("alertBanner");
    const alertMessage = document.getElementById("alertMessage");

    const resultCard = document.getElementById("resultCard");
    const captionOutput = document.getElementById("captionOutput");
    const altTextOutput = document.getElementById("altTextOutput");
    const engineUsedBadge = document.getElementById("engineUsedBadge");
    const detectedTagsContainer = document.getElementById("detectedTagsContainer");
    const paletteContainer = document.getElementById("paletteContainer");
    const copyBtn = document.getElementById("copyBtn");
    const copyText = document.getElementById("copyText");
    const copyIcon = document.getElementById("copyIcon");
    const copyAltBtn = document.getElementById("copyAltBtn");

    const valBackground = document.getElementById("valBackground");
    const valLighting = document.getElementById("valLighting");
    const valComposition = document.getElementById("valComposition");
    const valDimensions = document.getElementById("valDimensions");

    // Catalog Elements
    const catalogSearchInput = document.getElementById("catalogSearchInput");
    const clearCatalogBtn = document.getElementById("clearCatalogBtn");
    const catalogEmptyState = document.getElementById("catalogEmptyState");
    const catalogGrid = document.getElementById("catalogGrid");
    const CATALOG_KEY = "dam_image_catalog_v1";

    let currentSelectedFile = null;

    // Load saved API key from localStorage
    const savedApiKey = localStorage.getItem("gemini_api_key");
    if (savedApiKey) {
        apiKeyInput.value = savedApiKey;
    }

    // Initialize Catalog from localStorage on startup
    renderCatalog();

    // Toggle between AI Vision and Local Mode
    engineModeRadios.forEach(radio => {
        radio.addEventListener("change", (e) => {
            if (e.target.value === "ai") {
                modeAiLabel.classList.add("active");
                modeLocalLabel.classList.remove("active");
                apiKeyGroup.classList.remove("hidden");
                tagGroup.classList.add("hidden");
            } else {
                modeLocalLabel.classList.add("active");
                modeAiLabel.classList.remove("active");
                apiKeyGroup.classList.add("hidden");
                tagGroup.classList.remove("hidden");
            }
        });
    });

    // File selection & preview
    imageInput.addEventListener("change", (e) => {
        if (e.target.files && e.target.files[0]) {
            handleSelectedFile(e.target.files[0]);
        }
    });

    ["dragenter", "dragover"].forEach(eventName => {
        dropzone.addEventListener(eventName, (e) => {
            e.preventDefault();
            e.stopPropagation();
            dropzone.classList.add("dragover");
        });
    });

    ["dragleave", "drop"].forEach(eventName => {
        dropzone.addEventListener(eventName, (e) => {
            e.preventDefault();
            e.stopPropagation();
            dropzone.classList.remove("dragover");
        });
    });

    dropzone.addEventListener("drop", (e) => {
        const files = e.dataTransfer.files;
        if (files && files.length > 0) {
            handleSelectedFile(files[0]);
        }
    });

    function handleSelectedFile(file) {
        if (!file.type.startsWith("image/")) {
            showAlert("The selected file is not an image. Please choose a JPG, PNG, GIF, or BMP file.", "error");
            clearImagePreview();
            return;
        }

        const maxSizeBytes = 5 * 1024 * 1024;
        if (file.size > maxSizeBytes) {
            showAlert("Image exceeds the maximum allowed size of 5 MB.", "error");
            clearImagePreview();
            return;
        }

        hideAlert();
        currentSelectedFile = file;

        fileNameDisplay.textContent = file.name;
        fileSizeDisplay.textContent = formatBytes(file.size);
        fileDetails.classList.remove("hidden");

        const reader = new FileReader();
        reader.onload = (event) => {
            imagePreview.src = event.target.result;
            dropzonePrompt.classList.add("hidden");
            previewWrapper.classList.remove("hidden");
        };
        reader.readAsDataURL(file);
    }

    removeImageBtn.addEventListener("click", (e) => {
        e.stopPropagation();
        clearImagePreview();
    });

    function clearImagePreview() {
        currentSelectedFile = null;
        imageInput.value = "";
        imagePreview.src = "";
        previewWrapper.classList.add("hidden");
        dropzonePrompt.classList.remove("hidden");
        fileDetails.classList.add("hidden");
    }

    // Submit form
    captionForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        hideAlert();

        if (!currentSelectedFile) {
            showAlert("Please upload an image before generating a caption.", "error");
            dropzone.scrollIntoView({ behavior: "smooth", block: "center" });
            return;
        }

        const selectedMode = document.querySelector('input[name="engineMode"]:checked').value;
        const apiKey = apiKeyInput.value.trim();

        if (selectedMode === "ai" && !apiKey) {
            showAlert("Please paste your Gemini API key for AI Vision Mode, or switch to Core Java Local Mode.", "error");
            apiKeyInput.focus();
            return;
        }

        // Save API key if provided
        if (apiKey) {
            localStorage.setItem("gemini_api_key", apiKey);
        }

        const formData = new FormData();
        formData.append("image", currentSelectedFile);
        formData.append("mode", selectedMode);
        if (apiKey) formData.append("apiKey", apiKey);

        const tag = tagInput.value.trim();
        if (tag) formData.append("tag", tag);

        setLoadingState(true, selectedMode);

        try {
            const response = await fetch("/api/caption/generate", {
                method: "POST",
                body: formData
            });

            const data = await response.json();

            if (response.ok && data.success) {
                displayCaptionResult(data);
                saveToCatalog(imagePreview.src, data);
                showAlert("Caption generated and indexed in catalog!", "success");
            } else {
                const errorMsg = data.message || "Failed to generate caption. Please try another file.";
                showAlert(errorMsg, "error");
            }

        } catch (error) {
            console.error("Network or server error:", error);
            showAlert("Could not connect to Java server. Make sure Main.java is running on port 8080.", "error");
        } finally {
            setLoadingState(false, selectedMode);
        }
    });

    function displayCaptionResult(data) {
        captionOutput.textContent = `"${data.caption}"`;
        altTextOutput.textContent = data.altText || data.caption;

        if (data.details) {
            engineUsedBadge.textContent = `Engine: ${data.details.engineUsed || 'Vision AI'}`;

            // Detected Objects
            detectedTagsContainer.innerHTML = "";
            const objectsStr = data.details.detectedObjects || data.details.dominantSubjectHue || "Scene Subject";
            const tags = objectsStr.split(/[,;]+/).map(t => t.trim()).filter(t => t.length > 0);
            
            tags.forEach(tag => {
                const badge = document.createElement("span");
                badge.className = "detected-tag";
                badge.textContent = tag;
                detectedTagsContainer.appendChild(badge);
            });

            valBackground.textContent = data.details.backgroundType || "Natural Environment";
            valLighting.textContent = data.details.lightingCondition || "Natural Lighting";
            valComposition.textContent = data.details.composition || "Standard Framing";

            const w = data.details.imageWidth || "0";
            const h = data.details.imageHeight || "0";
            const orient = data.details.orientation || "Standard";
            valDimensions.textContent = `${orient} (${w} × ${h} px)`;
        }

        // Render Color Palette
        paletteContainer.innerHTML = "";
        if (data.palette && data.palette.length > 0) {
            data.palette.forEach(hex => {
                const swatch = document.createElement("div");
                swatch.className = "swatch-item";
                swatch.title = `Click to copy ${hex}`;
                swatch.innerHTML = `
                    <span class="swatch-color" style="background-color: ${hex}"></span>
                    <span>${hex}</span>
                `;
                swatch.addEventListener("click", () => {
                    navigator.clipboard.writeText(hex);
                    showAlert(`Copied color ${hex} to clipboard!`, "success");
                });
                paletteContainer.appendChild(swatch);
            });
        }

        resultCard.classList.remove("hidden");
        resultCard.scrollIntoView({ behavior: "smooth", block: "nearest" });
    }

    // Copy buttons
    copyBtn.addEventListener("click", async () => {
        const textToCopy = captionOutput.textContent.replace(/^"|"$/g, "");
        if (!textToCopy) return;

        try {
            await navigator.clipboard.writeText(textToCopy);
            copyText.textContent = "Copied!";
            copyIcon.textContent = "✓";
            copyBtn.style.borderColor = "#10b981";
            copyBtn.style.color = "#10b981";

            setTimeout(() => {
                copyText.textContent = "Copy Caption";
                copyIcon.textContent = "📋";
                copyBtn.style.borderColor = "";
                copyBtn.style.color = "";
            }, 2000);
        } catch (err) {
            console.error("Clipboard write failed:", err);
        }
    });

    copyAltBtn.addEventListener("click", async () => {
        const textToCopy = altTextOutput.textContent;
        if (!textToCopy) return;

        try {
            await navigator.clipboard.writeText(textToCopy);
            copyAltBtn.textContent = "Copied! ✓";
            setTimeout(() => {
                copyAltBtn.textContent = "Copy Alt-Text";
            }, 2000);
        } catch (err) {
            console.error("Clipboard write failed:", err);
        }
    });

    clearBtn.addEventListener("click", () => {
        clearImagePreview();
        captionForm.reset();
        hideAlert();
        resultCard.classList.add("hidden");
        captionOutput.textContent = "";
        altTextOutput.textContent = "";
        paletteContainer.innerHTML = "";
        detectedTagsContainer.innerHTML = "";
    });

    // =========================================================================
    // Catalog & Archive (DAM) Management
    // =========================================================================

    function saveToCatalog(thumbnailSrc, data) {
        if (!thumbnailSrc) return;

        let catalog = getStoredCatalog();
        const newItem = {
            id: Date.now(),
            thumbnail: thumbnailSrc,
            caption: data.caption,
            altText: data.altText,
            objects: data.details?.detectedObjects || data.details?.dominantSubjectHue || "Scene Item",
            engine: data.details?.engineUsed || "Vision AI",
            palette: data.palette || [],
            details: data.details || {},
            timestamp: new Date().toLocaleDateString(undefined, {
                month: "short",
                day: "numeric",
                hour: "2-digit",
                minute: "2-digit"
            })
        };

        // Add to front of list (max 30 items)
        catalog.unshift(newItem);
        if (catalog.length > 30) {
            catalog = catalog.slice(0, 30);
        }

        try {
            localStorage.setItem(CATALOG_KEY, JSON.stringify(catalog));
            renderCatalog(catalogSearchInput.value.toLowerCase().trim());
        } catch (e) {
            console.warn("Storage quota exceeded, trimming catalog:", e);
            catalog = catalog.slice(0, 10);
            try {
                localStorage.setItem(CATALOG_KEY, JSON.stringify(catalog));
                renderCatalog();
            } catch (ignored) {}
        }
    }

    function getStoredCatalog() {
        try {
            const raw = localStorage.getItem(CATALOG_KEY);
            return raw ? JSON.parse(raw) : [];
        } catch (e) {
            return [];
        }
    }

    function renderCatalog(filterText = "") {
        const catalog = getStoredCatalog();

        if (catalog.length === 0) {
            catalogEmptyState.classList.remove("hidden");
            catalogGrid.classList.add("hidden");
            catalogGrid.innerHTML = "";
            return;
        }

        // Apply search filter if query is present
        const filtered = catalog.filter(item => {
            if (!filterText) return true;
            const captionMatch = (item.caption || "").toLowerCase().includes(filterText);
            const objectsMatch = (item.objects || "").toLowerCase().includes(filterText);
            const engineMatch = (item.engine || "").toLowerCase().includes(filterText);
            const paletteMatch = (item.palette || []).some(hex => hex.toLowerCase().includes(filterText));
            return captionMatch || objectsMatch || engineMatch || paletteMatch;
        });

        if (filtered.length === 0) {
            catalogEmptyState.classList.remove("hidden");
            catalogEmptyState.querySelector(".empty-title").textContent = "No matching images found";
            catalogEmptyState.querySelector(".empty-desc").textContent = `No stored assets matched your query "${filterText}". Try searching another word.`;
            catalogGrid.classList.add("hidden");
            catalogGrid.innerHTML = "";
            return;
        }

        catalogEmptyState.classList.add("hidden");
        catalogEmptyState.querySelector(".empty-title").textContent = "Your image catalog is empty";
        catalogEmptyState.querySelector(".empty-desc").textContent = "Upload and analyze an image above to automatically store and index it here!";
        catalogGrid.classList.remove("hidden");
        catalogGrid.innerHTML = "";

        filtered.forEach(item => {
            const card = document.createElement("div");
            card.className = "catalog-card";

            const isLocal = (item.engine || "").toLowerCase().includes("local");
            const engineLabel = isLocal ? "Core Java" : "Vision AI";
            const engineClass = isLocal ? "catalog-engine-badge local" : "catalog-engine-badge";

            // Tags
            const tagPills = (item.objects || "")
                .split(/[,;]+/)
                .slice(0, 3)
                .map(t => `<span class="catalog-tag">${escapeHtml(t.trim())}</span>`)
                .join("");

            // Mini palette dots
            const paletteDots = (item.palette || [])
                .slice(0, 3)
                .map(hex => `<span class="mini-dot" style="background-color: ${hex}" title="${hex}"></span>`)
                .join("");

            card.innerHTML = `
                <img src="${item.thumbnail}" alt="Thumbnail" class="catalog-card-img">
                <div class="catalog-card-body">
                    <div class="catalog-meta-row">
                        <span>${item.timestamp || ''}</span>
                        <span class="${engineClass}">${engineLabel}</span>
                    </div>
                    <p class="catalog-card-caption">"${escapeHtml(item.caption || '')}"</p>
                    <div class="catalog-tags-row">
                        ${tagPills}
                    </div>
                    <div class="catalog-card-bottom">
                        <div class="catalog-mini-palette">
                            ${paletteDots}
                        </div>
                        <button type="button" class="btn-card-action" data-id="${item.id}">View Details</button>
                    </div>
                </div>
            `;

            // View Details click: restore into result section
            card.querySelector(".btn-card-action").addEventListener("click", () => {
                restoreItemIntoView(item);
            });

            catalogGrid.appendChild(card);
        });
    }

    function restoreItemIntoView(item) {
        // Set image preview
        imagePreview.src = item.thumbnail;
        dropzonePrompt.classList.add("hidden");
        previewWrapper.classList.remove("hidden");

        // Display results
        displayCaptionResult({
            caption: item.caption,
            altText: item.altText,
            details: item.details,
            palette: item.palette
        });

        showAlert("Loaded asset details from catalog!", "success");
    }

    // Search bar event listener (live search filtering as user types)
    catalogSearchInput.addEventListener("input", (e) => {
        renderCatalog(e.target.value.toLowerCase().trim());
    });

    // Clear catalog button
    clearCatalogBtn.addEventListener("click", () => {
        if (confirm("Are you sure you want to clear your saved image catalog history?")) {
            localStorage.removeItem(CATALOG_KEY);
            catalogSearchInput.value = "";
            renderCatalog();
            showAlert("Image catalog cleared.", "success");
        }
    });

    function escapeHtml(str) {
        if (!str) return "";
        return str.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
    }

    function showAlert(message, type) {
        alertMessage.textContent = message;
        alertBanner.className = `alert-banner ${type}`;
        alertBanner.classList.remove("hidden");
    }

    function hideAlert() {
        alertBanner.classList.add("hidden");
    }

    function setLoadingState(isLoading, mode) {
        if (isLoading) {
            generateBtn.disabled = true;
            generateBtn.querySelector(".btn-icon").textContent = "⏳";
            generateBtn.querySelector(".btn-text").textContent = mode === "ai" 
                ? "Calling Vision AI (Recognizing Objects & Details)..." 
                : "Analyzing Image Pixels in Core Java...";
        } else {
            generateBtn.disabled = false;
            generateBtn.querySelector(".btn-icon").textContent = "⚡";
            generateBtn.querySelector(".btn-text").textContent = "Generate Accurate Caption";
        }
    }

    function formatBytes(bytes) {
        if (bytes === 0) return "0 Bytes";
        const k = 1024;
        const sizes = ["Bytes", "KB", "MB"];
        const i = Math.floor(Math.log(bytes) / Math.log(k));
        return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + " " + sizes[i];
    }
});
