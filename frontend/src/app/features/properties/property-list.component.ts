import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { NzButtonModule } from 'ng-zorro-antd/button';
import { NzIconModule } from 'ng-zorro-antd/icon';
import { NzTagModule } from 'ng-zorro-antd/tag';
import { CurrentPropertyStore } from './current-property.store';
import { PropertyActions } from './property-actions.service';
import { Property } from './property.models';

/** Danh sách cơ sở với thêm/sửa/xóa. Hiện trong màn hình Cài đặt. */
@Component({
  selector: 'app-property-list',
  imports: [NzButtonModule, NzIconModule, NzTagModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './property-list.component.html',
})
export class PropertyListComponent {
  protected readonly store = inject(CurrentPropertyStore);
  private readonly actions = inject(PropertyActions);

  protected add(): void {
    void this.actions.openForm();
  }

  protected edit(property: Property): void {
    void this.actions.openForm(property);
  }

  protected remove(property: Property): void {
    this.actions.remove(property);
  }

  protected bankSummary(property: Property): string {
    return [property.bankName, property.bankAccount, property.bankAccountName]
      .filter((part) => !!part)
      .join(' - ');
  }
}
