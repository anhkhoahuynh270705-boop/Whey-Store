import { Directive, inject } from '@angular/core';
import { IdVisibilityService } from '../service/id-visibility.service';

@Directive({
  selector: '[appTechnicalId]',
  standalone: true,
  host: { '[style.display]': "visibility.visible() ? null : 'none'" },
})
export class TechnicalIdDirective {
  protected readonly visibility = inject(IdVisibilityService);
}
