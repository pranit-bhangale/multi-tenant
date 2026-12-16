import React from 'react';
import { X } from 'lucide-react';
import { Sidebar } from './Sidebar';

interface MobileDrawerProps {
  isOpen: boolean;
  onClose: () => void;
}

export const MobileDrawer: React.FC<MobileDrawerProps> = ({ isOpen, onClose }) => {
  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex md:hidden">
      <div className="fixed inset-0 bg-black/50 backdrop-blur-xs" onClick={onClose} aria-hidden="true" />
      <div className="relative z-10 h-full">
        <button
          onClick={onClose}
          className="absolute right-2 top-3 z-40 rounded-md p-1.5 text-muted-foreground hover:bg-accent hover:text-foreground"
          aria-label="Close navigation menu"
        >
          <X className="size-4" />
        </button>
        <Sidebar isCollapsed={false} onToggleCollapse={() => {}} onItemSelect={onClose} />
      </div>
    </div>
  );
};
