import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { IdVisibilityService } from '../service/id-visibility.service';

@Component({
  selector: 'app-id-visibility-toggle',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './id-visibility-toggle.component.html',
  styleUrl: './id-visibility-toggle.component.scss',
})
export class IdVisibilityToggleComponent {
  protected readonly visibility = inject(IdVisibilityService);
}
