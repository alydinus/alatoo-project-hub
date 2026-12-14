import { LIFECYCLE, OUTCOMES } from '../domain';
import { useI18n } from '../i18n/useI18n';
import type { ProjectStatus } from '../types';

export function LifecycleBar({ status }: { status: ProjectStatus }) {
  const { t } = useI18n();
  const steps = OUTCOMES.includes(status) ? [...LIFECYCLE, status] : LIFECYCLE;
  const currentIndex = steps.indexOf(status);
  return (
    <section className="lifecycle-section" aria-label={t('project.lifecycle')}>
      <ol className="lifecycle">
        {steps.map((step, index) => {
          const current = index === currentIndex;
          return (
            <li
              key={step}
              className={current ? 'lifecycle__step lifecycle__step--current' : 'lifecycle__step'}
              aria-current={current ? 'step' : undefined}
            >
              <span className="lifecycle__mark">
                {current ? t('project.currentStep') : index < currentIndex ? t('project.done') : ''}
              </span>
              <span>{t(`status.${step}`)}</span>
            </li>
          );
        })}
      </ol>
    </section>
  );
}
