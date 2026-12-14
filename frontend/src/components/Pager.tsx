import { useI18n } from '../i18n/useI18n';

interface PagerProps {
  page: number;
  size: number;
  total: number;
  onPage: (page: number) => void;
}

export function Pager({ page, size, total, onPage }: PagerProps) {
  const { t } = useI18n();
  const pages = Math.max(1, Math.ceil(total / size));
  if (pages <= 1) {
    return null;
  }
  return (
    <nav className="pager" aria-label={t('common.pages')}>
      <button type="button" className="button" disabled={page <= 0} onClick={() => onPage(page - 1)}>
        {t('common.prev')}
      </button>
      <span>{t('common.pageOf', { page: page + 1, pages })}</span>
      <button type="button" className="button" disabled={page >= pages - 1} onClick={() => onPage(page + 1)}>
        {t('common.next')}
      </button>
    </nav>
  );
}
