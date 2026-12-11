/** Limits from doc/design.md ("Images"); the server rejects bigger files. */
const FULL_LONG_EDGE = 2000
const THUMB_LONG_EDGE = 480
const JPEG_QUALITY = 0.85

export interface PreparedImage {
  image: Blob
  thumbnail: Blob
}

/** Scales (width, height) down so the long edge is at most `maxLongEdge`; never scales up. */
export function fitWithin(width: number, height: number, maxLongEdge: number): { width: number; height: number } {
  const scale = Math.min(1, maxLongEdge / Math.max(width, height))
  return { width: Math.max(1, Math.round(width * scale)), height: Math.max(1, Math.round(height * scale)) }
}

/**
 * Turns a picked photo (often 5 to 10 MB) into a JPEG of at most 2000 px plus a 480 px thumbnail.
 * Drawing on a canvas applies the EXIF orientation (createImageBitmap's default) and drops all EXIF data,
 * including the GPS position, so the server never receives it.
 */
export async function prepareImage(file: Blob): Promise<PreparedImage> {
  const bitmap = await createImageBitmap(file)
  try {
    const image = await encode(bitmap, FULL_LONG_EDGE)
    const thumbnail = await encode(bitmap, THUMB_LONG_EDGE)
    return { image, thumbnail }
  } finally {
    bitmap.close()
  }
}

function encode(bitmap: ImageBitmap, maxLongEdge: number): Promise<Blob> {
  const { width, height } = fitWithin(bitmap.width, bitmap.height, maxLongEdge)
  const canvas = document.createElement('canvas')
  canvas.width = width
  canvas.height = height
  const context = canvas.getContext('2d')
  if (!context) return Promise.reject(new Error('Canvas 2D is not available'))
  context.imageSmoothingQuality = 'high'
  context.drawImage(bitmap, 0, 0, width, height)
  return new Promise((resolve, reject) => {
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('Encoding the image failed'))), 'image/jpeg', JPEG_QUALITY)
  })
}
