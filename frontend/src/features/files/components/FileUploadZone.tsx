import React, { useRef, useState } from 'react';
import { UploadCloud, FileUp, Loader2 } from 'lucide-react';

interface FileUploadZoneProps {
  onFilesSelected: (files: File[]) => void;
  isUploading: boolean;
}

export const FileUploadZone: React.FC<FileUploadZoneProps> = ({ onFilesSelected, isUploading }) => {
  const [isDragOver, setIsDragOver] = useState(false);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const handleDragOver = (e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    if (!isUploading) setIsDragOver(true);
  };

  const handleDragLeave = (e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragOver(false);
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    setIsDragOver(false);
    if (isUploading) return;

    if (e.dataTransfer.files && e.dataTransfer.files.length > 0) {
      const droppedFiles = Array.from(e.dataTransfer.files);
      onFilesSelected(droppedFiles);
    }
  };

  const handleFileInputChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (e.target.files && e.target.files.length > 0) {
      const selectedFiles = Array.from(e.target.files);
      onFilesSelected(selectedFiles);
      e.target.value = ''; // Reset input to allow selecting same file again
    }
  };

  return (
    <div
      onDragOver={handleDragOver}
      onDragLeave={handleDragLeave}
      onDrop={handleDrop}
      onClick={() => !isUploading && fileInputRef.current?.click()}
      className={`relative overflow-hidden rounded-2xl border-2 border-dashed p-8 sm:p-10 text-center transition-all cursor-pointer select-none ${
        isDragOver
          ? 'border-[var(--link)] bg-blue-50/50 dark:bg-blue-950/20 scale-[1.005]'
          : 'border-[var(--border)] bg-[var(--surface)] hover:border-[var(--link)]/70 hover:shadow-xs'
      } ${isUploading ? 'pointer-events-none opacity-80' : ''}`}
    >
      <input
        ref={fileInputRef}
        type="file"
        multiple
        className="hidden"
        onChange={handleFileInputChange}
        disabled={isUploading}
      />

      <div className="flex flex-col items-center justify-center gap-3">
        {/* Upload badge icon */}
        <div className="flex h-14 w-14 items-center justify-center rounded-2xl bg-blue-500/10 text-[var(--link)] shadow-inner">
          {isUploading ? (
            <Loader2 className="h-7 w-7 animate-spin text-[var(--link)]" />
          ) : isDragOver ? (
            <FileUp className="h-7 w-7 animate-bounce text-[var(--link)]" />
          ) : (
            <UploadCloud className="h-7 w-7 text-[var(--link)]" />
          )}
        </div>

        {/* Action text */}
        <div>
          <p className="text-base font-semibold text-[var(--text)]">
            {isUploading ? (
              <span className="text-[var(--link)]">Uploading your file(s)...</span>
            ) : (
              <>
                <span className="text-[var(--link)] hover:underline">Click here</span> to upload your file or drag and drop
              </>
            )}
          </p>
          <p className="mt-1 text-xs text-[var(--text-secondary)]">
            Supported formats: SVG, PNG, JPG, PDF, DOC, ZIP, XLSX (up to 50MB each)
          </p>
        </div>
      </div>
    </div>
  );
};
