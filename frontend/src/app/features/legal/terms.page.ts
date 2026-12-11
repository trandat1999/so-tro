import { ChangeDetectionStrategy, Component } from '@angular/core';
import { APP_PATHS } from '../../core/app-paths';
import { LegalPageComponent } from './legal-page.component';
import { LEGAL_PROSE_STYLES } from './legal-prose';

@Component({
  selector: 'app-terms-page',
  imports: [LegalPageComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: LEGAL_PROSE_STYLES,
  template: `
    <app-legal-page
      heading="Điều khoản sử dụng"
      [otherPath]="privacyPath"
      otherLabel="Chính sách quyền riêng tư"
    >
      <h2>1. Phần mềm dùng để làm gì</h2>
      <p>
        Sổ Trọ giúp chủ nhà trọ ghi phòng, khách thuê, hợp đồng, số điện nước, hóa đơn và các lần
        thu tiền. Khách thuê chỉ xem hóa đơn qua đường dẫn, không cần tài khoản.
      </p>
      <p>
        Dùng phần mềm là bạn đồng ý các điều khoản này và
        <a [href]="privacyPath">Chính sách quyền riêng tư</a>.
      </p>

      <h2>2. Tài khoản</h2>
      <p>
        Người đăng ký phải tự quyết định được việc của mình theo pháp luật dân sự. Mỗi chủ trọ dùng
        một số điện thoại và một mật khẩu. Bạn giữ kín mật khẩu. Ai đăng nhập được vào tài khoản của
        bạn thì được coi là bạn, trừ khi bạn báo tài khoản bị người khác dùng.
      </p>
      <p>Đổi mật khẩu trong mục Cài đặt. Quên mật khẩu thì dùng chức năng trên trang đăng nhập.</p>

      <h2>3. Dữ liệu khách thuê</h2>
      <p>
        Bạn là người quyết định mục đích lưu dữ liệu khách thuê. Trước khi nhập số CCCD hoặc CMND,
        bạn phải đã có sự đồng ý của khách, hoặc phải lưu số đó để làm một thủ tục pháp luật bắt
        buộc (ví dụ khai báo tạm trú). Phần mềm hỏi bạn xác nhận điều này và lưu thời điểm xác nhận.
      </p>
      <p>
        Bạn chịu trách nhiệm về nội dung mình nhập. Không nhập dữ liệu của người khác để mua bán,
        phát tán, hoặc dùng vào việc trái pháp luật. Danh sách xuất ra chỉ để bạn tự khai báo, không
        gửi hộ sang cổng nhà nước.
      </p>

      <h2>4. Hóa đơn gửi cho khách</h2>
      <p>
        Đường dẫn hóa đơn là trang chỉ xem. Ai có đường dẫn đều mở được hóa đơn đó. Trang này không
        hiện số CCCD, số điện thoại hay tên khách. Bạn nên gửi đường dẫn cho đúng người và không đăng
        công khai.
      </p>

      <h2>5. Tiền và hóa đơn</h2>
      <p>
        Phần mềm tính tiền phòng, điện, nước và dịch vụ theo số bạn đã nhập. Bạn nên đối chiếu lại
        trước khi thu. Số tiền trên hóa đơn là căn cứ bạn dùng với khách; phần mềm không thay bạn
        thu tiền.
      </p>

      <h2>6. Việc không được làm</h2>
      <ul>
        <li>Dùng phần mềm vào việc trái pháp luật.</li>
        <li>Mua, bán hoặc đưa dữ liệu cá nhân của khách cho người không có quyền.</li>
        <li>Cố tình nhập sai để chiếm tiền hoặc để lộ dữ liệu của người khác.</li>
        <li>Phá, dò, hoặc làm nghẽn hệ thống.</li>
      </ul>

      <h2>7. Phí</h2>
      <p>
        Hiện chưa thu phí sử dụng. Nếu sau này có phí, người vận hành sẽ báo trước trong phần mềm.
        Bạn không bị thu nếu chưa đồng ý mức phí đó.
      </p>

      <h2>8. Ngừng dùng</h2>
      <p>
        Bạn có thể ngừng dùng bất kỳ lúc nào. Muốn xóa dữ liệu thì làm theo mục quyền của chủ thể
        trong Chính sách quyền riêng tư. Một số dữ liệu vẫn phải giữ khi pháp luật bắt buộc, hoặc
        còn nằm trong bản sao lưu cho đến khi bản đó hết hạn xóa.
      </p>

      <h2>9. Khi có thiệt hại</h2>
      <p>
        Người vận hành chịu trách nhiệm theo pháp luật Việt Nam nếu xử lý dữ liệu cá nhân trái luật
        hoặc để lộ dữ liệu do lỗi của phần mềm. Bạn chịu trách nhiệm với khách về dữ liệu mình nhập
        và về số tiền mình thu.
      </p>

      <h2>10. Luật áp dụng</h2>
      <p>
        Điều khoản này theo pháp luật nước Cộng hòa xã hội chủ nghĩa Việt Nam, gồm Luật Bảo vệ dữ
        liệu cá nhân số 91/2025/QH15. Có tranh chấp thì hai bên bàn bạc trước. Không xong thì đưa ra
        tòa án có thẩm quyền.
      </p>
      <p>
        Sửa điều khoản thì ghi ngày mới ở đầu trang. Việc xử lý dữ liệu đổi mục đích thì phải xin
        đồng ý lại, theo Chính sách quyền riêng tư.
      </p>
    </app-legal-page>
  `,
})
export class TermsPage {
  protected readonly privacyPath = APP_PATHS.privacy;
}
