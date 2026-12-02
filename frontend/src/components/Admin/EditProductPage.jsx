import React, { useEffect, useState } from "react";
import { useParams, useNavigate } from "react-router-dom";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import productApi from "../../api/productApi";

const normalizeImageUrl = (raw) => {
  if (!raw || typeof raw !== "string") return "";
  let trimmed = raw.trim();
  if (!trimmed) return "";

  if (trimmed.startsWith("data:image/")) {
    return trimmed;
  }

  try {
    if (trimmed.includes("google.") && trimmed.includes("imgurl=")) {
      const parsed = new URL(trimmed);
      const imgurl = parsed.searchParams.get("imgurl");
      if (imgurl) {
        trimmed = imgurl.trim();
      }
    }
  } catch {
    // Keep original trimmed string if URL parsing fails
  }

  if (
    !trimmed.startsWith("http://") &&
    !trimmed.startsWith("https://") &&
    !trimmed.startsWith("/") &&
    !trimmed.startsWith("data:")
  ) {
    trimmed = `https://${trimmed}`;
  }

  return trimmed;
};

const readAndOptimizeImageFile = (file) =>
  new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = () => reject(new Error("Failed to read image file"));
    reader.onload = () => {
      const dataUrl = reader.result;
      if (typeof dataUrl !== "string") {
        reject(new Error("Invalid image data"));
        return;
      }
      if (file.type === "image/svg+xml" || dataUrl.length < 150 * 1024) {
        resolve(dataUrl);
        return;
      }

      const img = new Image();
      img.onload = () => {
        const maxDim = 1000;
        let { width, height } = img;
        if (width > maxDim || height > maxDim) {
          const ratio = Math.min(maxDim / width, maxDim / height);
          width = Math.round(width * ratio);
          height = Math.round(height * ratio);
        }
        const canvas = document.createElement("canvas");
        canvas.width = width;
        canvas.height = height;
        const ctx = canvas.getContext("2d");
        if (!ctx) {
          resolve(dataUrl);
          return;
        }
        ctx.drawImage(img, 0, 0, width, height);
        const compressed = canvas.toDataURL("image/jpeg", 0.82);
        resolve(compressed.length < dataUrl.length ? compressed : dataUrl);
      };
      img.onerror = () => resolve(dataUrl);
      img.src = dataUrl;
    };
    reader.readAsDataURL(file);
  });

const productSchema = z.object({
  name: z.string().min(1, "Product name is required"),
  description: z.string().min(5, "Description must be at least 5 characters"),
  price: z.coerce.number().positive("Price must be greater than 0"),
  countInStock: z.coerce.number().min(0, "Stock count must be 0 or greater"),
  sku: z.string().optional(),
  category: z.string().optional(),
  brand: z.string().optional(),
  material: z.string().optional(),
  gender: z.string().optional(),
  sizes: z.string().optional(),
  colors: z.string().optional(),
  status: z.enum(["ACTIVE", "INACTIVE"]).default("ACTIVE"),
});

const EditProductPage = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const isEditing = !!id && id !== "new";

  const [imageList, setImageList] = useState([]);
  const [urlInput, setUrlInput] = useState("");
  const [brokenImages, setBrokenImages] = useState({});

  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors, isSubmitting, isLoading },
  } = useForm({
    resolver: zodResolver(productSchema),
    defaultValues: {
      name: "",
      description: "",
      price: 0,
      countInStock: 0,
      sku: "",
      category: "",
      brand: "",
      material: "",
      gender: "",
      sizes: "",
      colors: "",
      status: "ACTIVE",
    },
  });

  useEffect(() => {
    if (isEditing) {
      productApi
        .getProduct(id)
        .then((data) => {
          if (data) {
            setValue("name", data.name || "");
            setValue("description", data.description || "");
            setValue("price", data.price || 0);
            setValue("countInStock", data.countInStock || 0);
            setValue("sku", data.sku || "");
            setValue("category", data.categoryName || data.category || "");
            setValue("brand", data.brand || "");
            setValue("material", data.material || "");
            setValue("gender", data.gender || "");
            const active = data.isActive ?? data.active ?? true;
            setValue("status", active ? "ACTIVE" : "INACTIVE");
            setValue(
              "sizes",
              Array.isArray(data.sizes) ? data.sizes.join(", ") : data.sizes || ""
            );
            setValue(
              "colors",
              Array.isArray(data.colors) ? data.colors.join(", ") : data.colors || ""
            );
            const loadedImages =
              Array.isArray(data.images) && data.images.length > 0
                ? data.images.map((img) => img.url).filter(Boolean)
                : data.image
                ? [data.image]
                : [];
            setImageList(loadedImages);
            setBrokenImages({});
          }
        })
        .catch(() => {
          toast.error("Failed to load product details.");
        });
    }
  }, [id, isEditing, setValue]);

  const handleAddImageUrl = () => {
    const normalized = normalizeImageUrl(urlInput);
    if (!normalized) {
      toast.error("Please enter a valid image URL.");
      return;
    }
    if (imageList.includes(normalized)) {
      toast.info("This image URL is already added.");
      setUrlInput("");
      return;
    }
    setImageList((prev) => [...prev, normalized]);
    setUrlInput("");
  };

  const handleDeviceUpload = async (e) => {
    const files = Array.from(e.target.files || []);
    if (files.length === 0) return;

    const addedUrls = [];
    for (const file of files) {
      if (file.size > 5 * 1024 * 1024) {
        toast.error(`${file.name} exceeds 5MB limit.`);
        continue;
      }
      try {
        const optimizedDataUrl = await readAndOptimizeImageFile(file);
        addedUrls.push(optimizedDataUrl);
      } catch {
        toast.error(`Failed to read ${file.name}.`);
      }
    }

    if (addedUrls.length > 0) {
      setImageList((prev) => [...prev, ...addedUrls.filter((u) => !prev.includes(u))]);
      toast.success(
        addedUrls.length === 1
          ? "Image uploaded from device!"
          : `${addedUrls.length} images uploaded from device!`
      );
    }
    e.target.value = "";
  };

  const handleRemoveImage = (indexToRemove) => {
    setImageList((prev) => prev.filter((_, idx) => idx !== indexToRemove));
    setBrokenImages({});
  };

  const handleSetPrimaryImage = (indexToPromote) => {
    if (indexToPromote === 0) return;
    setImageList((prev) => {
      const target = prev[indexToPromote];
      return [target, ...prev.filter((_, idx) => idx !== indexToPromote)];
    });
    setBrokenImages({});
  };

  const onSubmit = async (data) => {
    const pendingUrl = normalizeImageUrl(urlInput);
    const finalImageUrls = pendingUrl && !imageList.includes(pendingUrl)
      ? [...imageList, pendingUrl]
      : [...imageList];

    const resolvedSku =
      data.sku && data.sku.trim()
        ? data.sku.trim()
        : !isEditing
        ? `SKU-${Date.now()}`
        : undefined;

    const formattedData = {
      name: data.name,
      description: data.description,
      price: Number(data.price),
      countInStock: Number(data.countInStock),
      ...(resolvedSku ? { sku: resolvedSku } : {}),
      category: data.category,
      brand: data.brand,
      material: data.material,
      gender: data.gender,
      isActive: data.status === "ACTIVE",
      sizes: data.sizes
        ? data.sizes.split(",").map((s) => s.trim()).filter(Boolean)
        : [],
      colors: data.colors
        ? data.colors.split(",").map((c) => c.trim()).filter(Boolean)
        : [],
      imageUrls: finalImageUrls,
    };

    try {
      if (isEditing) {
        await productApi.updateProduct(id, formattedData);
        toast.success("Product updated successfully!");
      } else {
        await productApi.createProduct(formattedData);
        toast.success("Product created successfully!");
      }
      await queryClient.invalidateQueries({ queryKey: ["adminProducts"] });
      await queryClient.invalidateQueries({ queryKey: ["products"] });
      navigate("/admin/products");
    } catch (err) {
      toast.error(
        err.response?.data?.message || "Failed to save product. Check inputs and try again."
      );
    }
  };

  if (isLoading) {
    return (
      <div className="max-w-4xl mx-auto p-6 text-center text-gray-500 font-medium">
        Loading product form...
      </div>
    );
  }

  return (
    <div className="max-w-4xl mx-auto p-6 bg-white rounded-lg border shadow-sm my-6">
      <div className="flex justify-between items-center mb-6">
        <h2 className="text-2xl font-bold">
          {isEditing ? "Edit Product" : "Add New Product"}
        </h2>
        <button
          type="button"
          onClick={() => navigate("/admin/products")}
          className="text-sm text-gray-600 font-semibold hover:underline"
        >
          ← Back to Products
        </button>
      </div>

      <form onSubmit={handleSubmit(onSubmit)}>
        <div className="mb-4">
          <label className="block text-xs font-semibold text-gray-700 mb-1">
            Product Name *
          </label>
          <input
            type="text"
            {...register("name")}
            className={`w-full p-2 border rounded text-sm focus:outline-none focus:ring-1 ${
              errors.name ? "border-red-500" : "border-gray-300 focus:ring-black"
            }`}
            placeholder="e.g. Premium Cotton Jacket"
          />
          {errors.name && (
            <p className="text-red-500 text-xs mt-1">{errors.name.message}</p>
          )}
        </div>

        <div className="mb-4">
          <label className="block text-xs font-semibold text-gray-700 mb-1">
            Description *
          </label>
          <textarea
            {...register("description")}
            rows={4}
            className={`w-full p-2 border rounded text-sm focus:outline-none focus:ring-1 ${
              errors.description ? "border-red-500" : "border-gray-300 focus:ring-black"
            }`}
            placeholder="Provide detailed description of the product..."
          />
          {errors.description && (
            <p className="text-red-500 text-xs mt-1">{errors.description.message}</p>
          )}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mb-4">
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">
              Price ($) *
            </label>
            <input
              type="number"
              step="0.01"
              {...register("price")}
              className={`w-full p-2 border rounded text-sm focus:outline-none focus:ring-1 ${
                errors.price ? "border-red-500" : "border-gray-300 focus:ring-black"
              }`}
            />
            {errors.price && (
              <p className="text-red-500 text-xs mt-1">{errors.price.message}</p>
            )}
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">
              Count in Stock *
            </label>
            <input
              type="number"
              {...register("countInStock")}
              className={`w-full p-2 border rounded text-sm focus:outline-none focus:ring-1 ${
                errors.countInStock ? "border-red-500" : "border-gray-300 focus:ring-black"
              }`}
            />
            {errors.countInStock && (
              <p className="text-red-500 text-xs mt-1">{errors.countInStock.message}</p>
            )}
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-4">
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">SKU</label>
            <input
              type="text"
              {...register("sku")}
              className="w-full p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black"
              placeholder="e.g. TR-JKT-001"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Category</label>
            <input
              type="text"
              {...register("category")}
              className="w-full p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black"
              placeholder="e.g. Top Wear"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Gender</label>
            <select
              {...register("gender")}
              className="w-full p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black bg-white"
            >
              <option value="">Unisex / All</option>
              <option value="Men">Men</option>
              <option value="Women">Women</option>
            </select>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-4">
          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Brand</label>
            <input
              type="text"
              {...register("brand")}
              className="w-full p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black"
              placeholder="e.g. Urban Threads"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Material</label>
            <input
              type="text"
              {...register("material")}
              className="w-full p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black"
              placeholder="e.g. 100% Organic Cotton"
            />
          </div>

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Status</label>
            <select
              {...register("status")}
              className="w-full p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black bg-white"
            >
              <option value="ACTIVE">Active</option>
              <option value="INACTIVE">Inactive</option>
            </select>
          </div>
        </div>

        <div className="mb-4">
          <label className="block text-xs font-semibold text-gray-700 mb-1">
            Sizes (comma-separated)
          </label>
          <input
            type="text"
            {...register("sizes")}
            className="w-full p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black"
            placeholder="S, M, L, XL"
          />
        </div>

        <div className="mb-4">
          <label className="block text-xs font-semibold text-gray-700 mb-1">
            Colors (comma-separated)
          </label>
          <input
            type="text"
            {...register("colors")}
            className="w-full p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black"
            placeholder="Black, Red, Blue"
          />
        </div>

        <div className="mb-6">
          <label className="block text-xs font-semibold text-gray-700 mb-2">
            Product Images (Upload from Device or Paste Live Image URL)
          </label>

          <div className="space-y-3">
            <div>
              <label className="block text-[11px] font-medium text-gray-500 mb-1">
                Upload from Device (max 5MB per image)
              </label>
              <input
                type="file"
                accept="image/*"
                multiple
                onChange={handleDeviceUpload}
                className="w-full p-2 border border-gray-300 rounded text-sm bg-gray-50 focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-[11px] font-medium text-gray-500 mb-1">
                Live Image Address URL
              </label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={urlInput}
                  onChange={(e) => setUrlInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") {
                      e.preventDefault();
                      handleAddImageUrl();
                    }
                  }}
                  className="flex-1 p-2 border border-gray-300 rounded text-sm focus:outline-none focus:ring-1 focus:ring-black"
                  placeholder="https://example.com/product-image.jpg"
                />
                <button
                  type="button"
                  onClick={handleAddImageUrl}
                  className="bg-gray-900 text-white px-4 py-2 rounded text-xs font-semibold hover:bg-gray-700 transition whitespace-nowrap"
                >
                  Add URL
                </button>
              </div>
              <p className="text-[11px] text-gray-400 mt-1">
                Tip: Click &quot;Add URL&quot; to preview and add multiple links, or paste one and save directly.
              </p>
            </div>

            {imageList.length > 0 && (
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-2">
                {imageList.map((imgUrl, index) => (
                  <div
                    key={`${index}-${imgUrl.slice(0, 32)}`}
                    className="relative border rounded-lg p-2 bg-gray-50 flex flex-col gap-2"
                  >
                    <div className="w-full h-28 bg-white rounded overflow-hidden border flex items-center justify-center">
                      {brokenImages[index] ? (
                        <span className="text-[11px] text-red-500 text-center px-2">
                          Could not preview image URL
                        </span>
                      ) : (
                        <img
                          src={imgUrl}
                          alt={`Product preview ${index + 1}`}
                          referrerPolicy="no-referrer"
                          onError={() =>
                            setBrokenImages((prev) => ({ ...prev, [index]: true }))
                          }
                          className="w-full h-full object-cover"
                        />
                      )}
                    </div>
                    <div className="flex items-center justify-between text-[11px]">
                      {index === 0 ? (
                        <span className="font-semibold text-emerald-700">Primary</span>
                      ) : (
                        <button
                          type="button"
                          onClick={() => handleSetPrimaryImage(index)}
                          className="text-blue-600 font-semibold hover:underline"
                        >
                          Set Primary
                        </button>
                      )}
                      <button
                        type="button"
                        onClick={() => handleRemoveImage(index)}
                        className="text-red-600 font-semibold hover:underline"
                      >
                        Remove
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        <button
          type="submit"
          disabled={isSubmitting}
          className="w-full bg-black text-white py-3 rounded-lg font-semibold hover:bg-gray-800 transition disabled:opacity-50"
        >
          {isSubmitting
            ? "Saving Product..."
            : isEditing
            ? "Update Product"
            : "Create Product"}
        </button>
      </form>
    </div>
  );
};

export default EditProductPage;
