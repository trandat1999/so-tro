import { ChangeDetectionStrategy, Component } from '@angular/core';
import { APP_PATHS } from '../../core/app-paths';
import { LegalPageComponent } from './legal-page.component';
import { LEGAL_OPERATOR, LEGAL_POLICY_VERSION } from './legal-meta';
import { LEGAL_PROSE_STYLES } from './legal-prose';

@Component({
  selector: 'app-privacy-page',
  imports: [LegalPageComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: LEGAL_PROSE_STYLES,
  template: `
    <app-legal-page
      heading="Chính sách quyền riêng tư"
      [otherPath]="termsPath"
      otherLabel="Điều khoản sử dụng"
    >
      <p>
        Chính sách này nói rõ Sổ Trọ xử lý dữ liệu cá nhân thế nào, theo Luật Bảo vệ dữ liệu cá nhân
        số 91/2025/QH15 (có hiệu lực từ 01/01/2026) và Nghị định số 356/2025/NĐ-CP.
      </p>
      <p>Phiên bản văn bản: {{ version }}.</p>

      <h2>1. Ai chịu trách nhiệm</h2>
      <p>
        <strong>Với dữ liệu của chủ trọ</strong> (họ tên, số điện thoại, mật khẩu, nhà trọ, tài khoản
        nhận tiền), người vận hành phần mềm Sổ Trọ là bên kiểm soát và xử lý dữ liệu.
      </p>
      <p>
        <strong>Với dữ liệu của khách thuê</strong> (họ tên, số điện thoại, số CCCD hoặc CMND, quê
        quán, năm sinh, ghi chú, hợp đồng, hóa đơn), chủ trọ là bên kiểm soát dữ liệu. Chủ trọ quyết
        định nhập gì và để làm gì. Người vận hành chỉ xử lý các dữ liệu đó theo việc chủ trọ thao tác
        trên phần mềm, không dùng cho mục đích riêng của mình.
      </p>
      <p>Sổ Trọ không mua, không bán dữ liệu cá nhân.</p>

      <h2>2. Dữ liệu được xử lý</h2>
      <p>Dữ liệu chủ trọ:</p>
      <ul>
        <li>Họ tên và số điện thoại, để tạo tài khoản và đăng nhập.</li>
        <li>Mật khẩu, chỉ lưu dạng đã băm. Không ai xem lại mật khẩu gốc.</li>
        <li>Tên nhà, địa chỉ, tên ngân hàng, số tài khoản và tên chủ tài khoản để ghi trên hóa đơn.</li>
      </ul>
      <p>Dữ liệu khách thuê do chủ trọ nhập:</p>
      <ul>
        <li>Họ tên, số điện thoại, quê quán, năm sinh, ghi chú.</li>
        <li>Số CCCD hoặc CMND, nếu chủ trọ có nhập.</li>
        <li>Hợp đồng, chỉ số điện nước, hóa đơn và các lần thanh toán.</li>
      </ul>
      <p>
        Số CCCD, số CMND và số định danh cá nhân là dữ liệu cá nhân cơ bản theo khoản 7 Điều 3 Nghị
        định 356/2025/NĐ-CP. Ảnh chụp thẻ căn cước mới là dữ liệu cá nhân nhạy cảm theo điểm i khoản
        1 Điều 4 nghị định này. Sổ Trọ không xin và không lưu ảnh thẻ.
      </p>
      <p>
        Số tài khoản nhận tiền nhà là thông tin tài khoản số, thuộc dữ liệu cơ bản theo khoản 10 Điều
        3 nghị định này. Phần mềm không lưu mật khẩu ngân hàng, số thẻ hay lịch sử giao dịch.
      </p>

      <h2>3. Mục đích</h2>
      <ul>
        <li>Tạo tài khoản, đăng nhập, đổi mật khẩu.</li>
        <li>Ghi phòng, khách, hợp đồng, điện nước, hóa đơn và công nợ.</li>
        <li>Hiện thông tin chuyển khoản và mã QR trên hóa đơn để khách trả tiền.</li>
        <li>Xuất danh sách khách để chủ trọ tự khai báo tạm trú.</li>
      </ul>
      <p>
        Không dùng dữ liệu để quảng cáo. Không gộp việc đồng ý các mục đích này với một mục đích
        khác. Im lặng không được coi là đồng ý.
      </p>

      <h2>4. Vì sao được xử lý</h2>
      <p>
        Chủ trọ đồng ý khi đăng ký, bằng ô không được tích sẵn. Phần mềm lưu thời điểm đồng ý và số
        phiên bản chính sách. Đồng ý này chỉ cho việc tạo tài khoản và vận hành phần mềm. Bạn rút
        đồng ý được; khi đó tài khoản không còn dùng tiếp nếu việc xử lý là điều kiện để giữ tài
        khoản.
      </p>
      <p>
        Với số CCCD của khách, chủ trọ phải có sự đồng ý của khách, hoặc một căn cứ pháp luật khác
        (Điều 19 Luật 91/2025/QH15, ví dụ thủ tục nhà nước bắt buộc). Ô xác nhận trên form khách
        không được tích sẵn. Phần mềm lưu thời điểm chủ trọ xác nhận.
      </p>

      <h2>5. Lưu bao lâu</h2>
      <p>
        Dữ liệu được lưu trong thời gian tài khoản còn dùng và còn cần cho việc quản lý phòng hoặc
        cho thủ tục pháp luật. Chủ trọ xóa được số CCCD ngay trong form khách. Xóa số thì phần mềm
        không giữ số đó trên bản ghi khách.
      </p>
      <p>
        Bản sao lưu trên máy chủ giữ tối đa 14 ngày. Bản đưa ra nơi lưu trữ ngoài giữ tối đa 30 ngày,
        rồi xóa. Trong thời gian đó, dữ liệu đã xóa trên phần mềm vẫn có thể còn trong bản sao lưu.
      </p>

      <h2>6. Ai được xem</h2>
      <ul>
        <li>Chủ trọ chỉ xem được dữ liệu của chính mình.</li>
        <li>
          Trang hóa đơn công khai không hiện số CCCD, số điện thoại hay tên khách thuê. Người có
          đường dẫn xem được các khoản tiền, kỳ hóa đơn và tài khoản nhận tiền.
        </li>
        <li>
          Khi hiện mã QR, trình duyệt gửi tên ngân hàng, số tài khoản, số tiền và nội dung chuyển
          khoản tới dịch vụ VietQR để vẽ mã. Không gửi số CCCD.
        </li>
        <li>Không đưa dữ liệu cho bên khác để quảng cáo hoặc để bán.</li>
      </ul>
      <p>
        Phần mềm được làm để chạy trên máy chủ do người vận hành thuê. Người vận hành cần đặt máy
        chủ tại Việt Nam. Nếu dữ liệu được đưa sang máy chủ ngoài Việt Nam, đó là chuyển dữ liệu cá
        nhân xuyên biên giới. Người vận hành phải làm đánh giá tác động theo Điều 20 Luật
        91/2025/QH15 và nộp hồ sơ trong 60 ngày kể từ lần chuyển đầu tiên.
      </p>

      <h2>7. Quyền của bạn</h2>
      <p>Bạn được:</p>
      <ul>
        <li>Biết dữ liệu của mình đang được xử lý.</li>
        <li>Đồng ý hoặc không đồng ý, và rút lại sự đồng ý.</li>
        <li>Xem, sửa, yêu cầu cung cấp, xóa, hạn chế hoặc phản đối việc xử lý.</li>
        <li>Khiếu nại, tố cáo, khởi kiện và yêu cầu bồi thường theo pháp luật.</li>
      </ul>
      <p>
        Chủ trọ tự sửa họ tên trong dữ liệu nhà trọ, tự xóa số CCCD của khách, hoặc gửi yêu cầu cho
        người vận hành theo mục Liên hệ. Khách thuê gửi yêu cầu cho chủ trọ của mình. Chủ trọ phải
        chuyển yêu cầu đó cho người vận hành nếu việc xóa hoặc sửa cần làm trên hệ thống.
      </p>
      <p>Thời hạn trả lời theo Điều 5 Nghị định 356/2025/NĐ-CP:</p>
      <ul>
        <li>Báo đã nhận yêu cầu trong 02 ngày làm việc.</li>
        <li>Xem hoặc sửa: xong trong 10 ngày. Nếu phải nhờ bên xử lý thì 15 ngày.</li>
        <li>Rút đồng ý, hạn chế hoặc phản đối: xong trong 15 ngày. Nếu phải nhờ bên khác thì 20 ngày.</li>
        <li>Xóa: xong trong 20 ngày. Nếu phải nhờ bên khác thì 30 ngày.</li>
      </ul>
      <p>
        Mỗi loại việc chỉ được gia hạn một lần, không quá đúng khoảng thời gian của việc đó, và phải
        nói rõ lý do. Không xóa khi pháp luật bắt buộc phải giữ, hoặc khi việc xử lý không cần sự
        đồng ý theo Điều 19 Luật 91/2025/QH15.
      </p>

      <h2>8. Cách bảo vệ</h2>
      <ul>
        <li>Mật khẩu được băm trước khi lưu.</li>
        <li>Số CCCD được mã hóa khi ghi vào cơ sở dữ liệu. Màn hình chỉ hiện 4 số cuối.</li>
        <li>Số CCCD không ghi vào nhật ký hệ thống và không đưa lên trang hóa đơn công khai.</li>
        <li>Mỗi chủ trọ chỉ truy cập dữ liệu gắn với tài khoản của mình.</li>
      </ul>

      <h2>9. Khi dữ liệu bị lộ</h2>
      <p>
        Nếu phát hiện vi phạm có thể gây tổn hại đến quốc phòng, an ninh, trật tự, an toàn xã hội,
        hoặc xâm phạm tính mạng, sức khỏe, danh dự, nhân phẩm, tài sản của người có dữ liệu, người
        vận hành báo cơ quan chuyên trách bảo vệ dữ liệu cá nhân chậm nhất là 72 giờ kể từ khi phát
        hiện, theo Điều 23 Luật 91/2025/QH15, và báo cho chủ trọ khi việc lộ có thể ảnh hưởng đến
        chủ trọ hoặc khách của họ.
      </p>

      <h2>10. Sửa chính sách</h2>
      <p>
        Sửa câu chữ cho dễ hiểu thì cập nhật ngày ở đầu trang. Đổi mục đích xử lý, thêm loại dữ liệu,
        hoặc thêm bên nhận dữ liệu thì phải xin đồng ý lại. Đồng ý cũ không bị đem dùng cho mục đích
        mới.
      </p>

      <h2>11. Liên hệ</h2>
      @if (hasContact) {
        <p>Gửi yêu cầu về dữ liệu cá nhân cho người vận hành phần mềm Sổ Trọ:</p>
        <ul>
          @if (phone) {
            <li>Điện thoại: {{ phone }}</li>
          }
          @if (email) {
            <li>Email: <a [href]="'mailto:' + email">{{ email }}</a></li>
          }
        </ul>
      } @else {
        <p class="notice">
          Người vận hành chưa công bố số điện thoại và email tại đây. Trước khi mở đăng ký công khai,
          phải điền thông tin liên hệ để chủ trọ gửi được yêu cầu xem, sửa hoặc xóa dữ liệu.
        </p>
      }
      <p>
        Khách thuê muốn xem, sửa hoặc xóa dữ liệu của mình thì liên hệ chủ trọ đang cho thuê. Chủ trọ
        là người quyết định dữ liệu đó.
      </p>
    </app-legal-page>
  `,
})
export class PrivacyPage {
  protected readonly termsPath = APP_PATHS.terms;
  protected readonly version = LEGAL_POLICY_VERSION;
  protected readonly phone = LEGAL_OPERATOR.phone.trim();
  protected readonly email = LEGAL_OPERATOR.email.trim();
  protected readonly hasContact = this.phone !== '' || this.email !== '';
}
