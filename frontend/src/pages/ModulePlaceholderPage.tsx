interface ModulePlaceholderPageProps {
  title: string;
}

export function ModulePlaceholderPage({ title }: ModulePlaceholderPageProps) {
  return (
    <div className="mx-auto max-w-5xl">
      <div className="rounded-xl border border-dashed border-slate-300 bg-white p-10 text-center">
        <h1 className="text-xl font-semibold text-slate-900">{title}</h1>
        <p className="mt-2 text-sm text-slate-500">
          This module shell is ready. Implementation is scheduled for a later stage.
        </p>
      </div>
    </div>
  );
}
