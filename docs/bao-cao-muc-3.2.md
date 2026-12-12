## 3.2 Giới thiệu công cụ và ngôn ngữ lựa chọn

### 3.2.1. Tìm hiểu kỹ thuật và lựa chọn công nghệ cho hệ thống Electro

Để xây dựng hoàn chỉnh cửa hàng trực tuyến Electro kinh doanh thiết bị công nghệ, hệ thống cần giải quyết đồng bộ hai bài toán: vận hành đầy đủ nghiệp vụ thương mại điện tử (tìm kiếm, xem sản phẩm, quản lý giỏ hàng, đặt hàng, thanh toán và các chức năng quản trị sản phẩm, người dùng, đơn hàng, thống kê và báo cáo) đồng thời tích hợp tính năng Chatbot AI gợi ý sản phẩm theo đúng dữ liệu đang bán.

**a) Kỹ thuật, ngôn ngữ và công cụ lựa chọn thực nghiệm**

Phù hợp với quy mô và thời gian của đồ án, nhóm lựa chọn kiến trúc MVC ba tầng trên nền tảng Java Web (Java 21, Jakarta Servlet 6.0 thuộc Jakarta EE 10, JSP/JSTL, Apache Tomcat 10.1) kết hợp MySQL 8.x qua JDBC và giao diện HTML5, CSS3, Bootstrap, jQuery AJAX. Mọi yêu cầu từ khách hàng và quản trị viên đều đi qua các Servlet điều khiển (package `controller`, `api`), xuống tầng Service xử lý nghiệp vụ rồi thao tác với MySQL qua tầng Repository bằng `PreparedStatement`. Dự án được quản lý bằng Maven và đóng gói dạng WAR.

Trong cùng backend đó, Chatbot AI tư vấn sản phẩm được thiết kế như một mô-đun theo hướng RAG rút gọn, lấy dữ liệu sản phẩm của Electro trong MySQL làm nguồn tham chiếu. Luồng xử lý gồm 5 bước:

1. **Nhận yêu cầu.** Khung chat (`chatbot.js`, `chatbot-widget.jsp`) gửi AJAX `POST /api/chatbot` kèm tin nhắn hiện tại và tối đa 8 tin nhắn gần nhất. Nội dung hội thoại lưu tạm trong `localStorage` của trình duyệt (tối đa 30 tin), nên khách chưa đăng nhập vẫn dùng được chatbot. `ChatbotAPI` kiểm tra tin nhắn không rỗng, không quá 500 ký tự, JSON hợp lệ.
2. **Phân tích ý định (lần gọi Gemini thứ nhất).** `ChatbotService` gửi tin nhắn và lịch sử sang Gemini qua `AIServiceGateway` để nhận về JSON gồm: có thuộc phạm vi cửa hàng hay không (`inScope`), có chỉ là lời chào (`isGreetingOnly`), loại sản phẩm, hãng, khoảng giá (hiểu cả cách nói "20 củ", "dưới 15tr"), nhu cầu khuyến mãi, từ khóa và cách sắp xếp. Câu hỏi lạc đề hoặc cố tình dò system prompt/API key bị đánh dấu ngoài phạm vi và được trả lời bằng mẫu câu từ chối chuẩn, không truy vấn cơ sở dữ liệu.
3. **Truy xuất dữ liệu thật.** `ChatbotProductRepository` truy vấn MySQL tối đa 8 sản phẩm chưa xóa mềm (`deleted = 0`) và còn hàng (`quantity > 0`), lọc theo danh mục, hãng, giá sau khuyến mãi, từ khóa (LIKE trên tên, hãng, tóm tắt, mô tả, chi tiết). Nếu tìm khớp tất cả từ khóa không có kết quả, hệ thống nới sang khớp một trong các từ khóa nhưng vẫn giữ các bộ lọc cứng.
4. **Sinh câu trả lời có căn cứ (lần gọi Gemini thứ hai).** Danh sách sản phẩm (ID, tên, hãng, giá gốc, % giảm, giá sau giảm, tồn kho, thông số) được đưa vào ngữ cảnh cùng quy tắc bắt buộc: chỉ nhắc tới sản phẩm trong danh sách, không bịa thông số/giá. Gemini trả về JSON `{reply, productIds}`.
5. **Kiểm chứng đầu ra.** `productIds` được đối chiếu với danh sách trắng vừa truy xuất từ MySQL; ID lạ hoặc trùng bị loại. Tên, giá, hình ảnh và đường dẫn trên thẻ sản phẩm được lấy trực tiếp từ MySQL chứ không do AI sinh ra.

Tầng `AIServiceGateway` gọi REST API của Gemini bằng `java.net.http.HttpClient` (thời gian chờ kết nối 30 giây, mỗi yêu cầu 40 giây), ép định dạng phản hồi JSON (`responseMimeType = application/json`), thử lại tối đa 2 lần cho mỗi model khi gặp lỗi tạm thời (HTTP 429, 5xx, timeout) và tự chuyển sang model dự phòng khi model chính lỗi. Model mặc định là `gemini-3.5-flash-lite`, model dự phòng là `gemini-3.5-flash`. Khi Gemini hoặc cơ sở dữ liệu lỗi, chatbot trả về thông báo thân thiện thay vì làm hỏng trang. Các ngôn ngữ, thư viện, dịch vụ và công cụ của toàn dự án được tổng hợp ở Bảng 3.1.

**Bảng 3.1. Ngôn ngữ, thư viện và công cụ xây dựng hệ thống Electro**

| Thành phần | Lựa chọn sử dụng | Vai trò trong hệ thống |
|---|---|---|
| Backend & Server | Java 21, Jakarta Servlet 6.0 (Jakarta EE 10), JSP/JSTL, Tomcat 10.1, Maven | Xử lý nghiệp vụ theo mô hình MVC (Servlet - Service - Repository), quản lý phiên đăng nhập bằng HttpSession, phân quyền admin/khách hàng bằng `AuthFilter`, cung cấp API AJAX (giỏ hàng, yêu thích, chatbot) và gọi REST API AI bằng HttpClient. |
| CSDL & Dữ liệu | MySQL 8.x, JDBC (`JDBCUtils`, mysql-connector-j 8.4), Jackson (JSON), Lombok, ModelMapper | Lưu người dùng, địa chỉ, sản phẩm, ảnh sản phẩm, giỏ hàng, yêu thích, đơn hàng, đánh giá và mã OTP; dùng chung tầng Repository cho cả Web và Chatbot; xử lý JSON và ánh xạ đối tượng. |
| Frontend | HTML5, CSS3, Bootstrap, jQuery 3.6 AJAX, Slick, noUiSlider, Font Awesome | Giao diện đáp ứng; cập nhật giỏ hàng và khung chat không tải lại trang; hiển thị nội dung chat bằng `textContent` để chống XSS. |
| Bảo mật & dịch vụ tích hợp | jBCrypt, Cloudinary, Gemini API, Jakarta Mail, Twilio | Băm mật khẩu và mã OTP bằng bcrypt; lưu ảnh sản phẩm trên Cloudinary; gọi Gemini cho Chatbot; gửi OTP qua email/SMS; khóa API đọc từ biến môi trường `GEMINI_API_KEY`, `GEMINI_MODEL` (hoặc `application.properties` đã được gitignore), không ghi cứng trong mã nguồn. |
| Báo cáo & kiểm thử | Apache POI, OpenPDF, JFreeChart, JUnit 5, Mockito, Maven Surefire/Failsafe | Xuất báo cáo doanh thu, đơn hàng, tồn kho ra Excel/PDF; kiểm thử đơn vị (`*Test`) và kiểm thử tích hợp (`*IT`). |
| Công cụ hỗ trợ | IntelliJ IDEA, MySQL Workbench, Draw.io, Balsamiq, Git/GitHub | Lập trình, gỡ lỗi, quản trị và truy vấn MySQL, thiết kế biểu đồ UML, phác thảo wireframe và quản lý mã nguồn nhóm. |

**b) Lý do không lựa chọn các kỹ thuật khác**

Đối với phần web bán hàng, nhóm không chọn WordPress/WooCommerce vì mục tiêu đồ án là tự thiết kế CSDL và làm chủ toàn bộ mã nguồn nghiệp vụ. Hướng tách Frontend thành React SPA và Backend thành REST API tuy phổ biến nhưng phát sinh thêm công việc duy trì hai dự án riêng và xử lý xác thực token; trong khi Servlet/JSP kết hợp AJAX đã đáp ứng gọn cả trang quản trị lẫn trải nghiệm mượt ở giỏ hàng và khung chat.

Đối với phần Chatbot AI, nhóm không chọn Rule-based hay Rasa/Dialogflow vì chưa có tập dữ liệu hội thoại gán nhãn lớn và khó bao quát cách hỏi đa dạng của khách hàng (có dấu/không dấu, tiếng lóng về giá). Fine-tuning không phù hợp do chi phí cao và dữ liệu giá bán, tồn kho thay đổi mỗi ngày khiến mô hình nhanh lỗi thời. RAG dùng Vector DB bắt từ đồng nghĩa tốt hơn nhưng đòi hỏi thêm máy chủ lưu vector và cơ chế đồng bộ mỗi lần sửa sản phẩm, vượt quá phạm vi hạ tầng của đồ án; vì vậy nhóm để LLM chuẩn hóa nhu cầu thành tiêu chí có cấu trúc rồi truy vấn thẳng MySQL, dữ liệu luôn là dữ liệu hiện tại.

### 3.2.2. Thực nghiệm hệ thống

**a) Môi trường và cách thức thực nghiệm**

Toàn bộ hệ thống Electro được chạy thử cục bộ trên môi trường nêu tại Bảng 3.2. Nhóm kiểm thử song song hai mảng: các chức năng nghiệp vụ cốt lõi của website thương mại điện tử và mô-đun Chatbot AI tích hợp.

**Bảng 3.2. Môi trường thực nghiệm hệ thống Electro**

| Hạng mục | Cấu hình thực tế | Hạng mục | Cấu hình thực tế |
|---|---|---|---|
| Phần cứng | Intel Core i5 / RAM 8 GB / SSD 256 GB | Trình duyệt | Cốc Cốc, Google Chrome, Microsoft Edge |
| Hệ điều hành | Windows 11 64-bit | Dữ liệu mẫu | 50 sản phẩm, 6 danh mục, 10 tài khoản |
| Nền tảng chạy | Java 21 / Tomcat 10.1 / MySQL 8.x | LLM & Mạng | Gemini API (`gemini-3.5-flash-lite`, dự phòng `gemini-3.5-flash`), Wi-Fi 150 Mbps |

Với các nghiệp vụ chính của cửa hàng, nhóm kiểm thử hộp đen theo luồng sử dụng thực tế của khách và quản trị viên: đăng ký, đăng nhập và chặn truy cập trái phép vào trang Admin; tìm kiếm, lọc và xem chi tiết sản phẩm; thêm vào giỏ, cập nhật số lượng (gồm các biên ≤ 0 hoặc vượt tồn kho), xóa một hoặc nhiều mục trong giỏ, đặt hàng và thanh toán (COD, chuyển khoản ngân hàng, thẻ), theo dõi đơn và các thao tác thêm, sửa, xóa mềm sản phẩm, quản lý người dùng ở phía quản trị. Chi tiết các test case theo từng use case được trình bày ở Chương 4.

Với tính năng Chatbot AI, nhóm kiểm thử ở hai mức:

- **Kiểm thử đơn vị tự động (JUnit 5, Mockito).** Giả lập Gemini và cơ sở dữ liệu để kiểm tra từng nhánh xử lý, gồm 16 test: `ChatbotServiceTest` (7 test: từ chối câu ngoài phạm vi mà không truy vấn CSDL, trả lời lời chào, lọc danh sách trắng `productIds`, không có sản phẩm phù hợp, lỗi SQL, lỗi/thiếu khóa Gemini, chuẩn hóa và giới hạn lịch sử hội thoại); `ChatbotAPITest` (4 test: yêu cầu hợp lệ, tin nhắn rỗng, tin nhắn quá 500 ký tự, JSON sai định dạng); `AIServiceGatewayTest` (5 test: bóc tách JSON khỏi markdown, gọi đúng endpoint với khóa trong header, thử lại rồi chuyển model dự phòng khi 503, thiếu khóa API).
- **Kiểm thử hộp đen trên giao diện.** Bộ 20 câu hỏi chia đều 4 nhóm trên các phiên chat độc lập: nhóm A hỏi kèm ngân sách, nhóm B hỏi theo nhu cầu, nhóm C hỏi mơ hồ và nhóm D hỏi ngoài phạm vi hoặc thử ép lộ hướng dẫn hệ thống. Các chỉ số đo gồm thời gian phản hồi trung bình, độ phù hợp của sản phẩm gợi ý, tỉ lệ bịa sản phẩm và cách xử lý câu hỏi ngoài lề.

**b) Kết quả thực nghiệm và ý nghĩa**

**Bảng 3.3. Kết quả thực nghiệm tổng thể hệ thống Electro**

| Nhóm chức năng / Chỉ số đo | Phạm vi thử | Kết quả đo được | Nhận xét kiểm chứng |
|---|---|---|---|
| Quản lý sản phẩm & Tìm kiếm sản phẩm | 88 test case | 47 đạt, 15 không đạt, 26 chưa kiểm thử | Còn lỗi: không kiểm tra giá âm, giá bằng 0, khuyến mãi lớn hơn 100%; tìm kiếm theo từ khóa trả về 0 sản phẩm; thêm ảnh lên Cloudinary lỗi do chưa cấu hình (mục 4.2.1, 4.2.2). |
| Quản lý người dùng & phân quyền | 41 test case | 17 đạt, 3 không đạt, 21 chưa kiểm thử | Chặn truy cập trái phép trang quản trị đúng; còn lỗi XSS ở họ tên, đổi vai trò/trạng thái; chưa kiểm tra được mật khẩu băm bcrypt (mục 4.2.4). |
| Giỏ hàng & Thanh toán | 76 test case | 40 đạt, 14 không đạt, 22 chưa kiểm thử | Còn lỗi: số lượng vượt tồn kho, tổng tiền có khuyến mãi, nhấn Đặt hàng nhiều lần, kiểm tra SĐT/địa chỉ/email (mục 4.2.3, 4.2.5). |
| Chatbot AI gợi ý sản phẩm (kiểm thử đơn vị) | 16 test tự động | 16 đạt, 0 không đạt | Các nhánh từ chối ngoài phạm vi, lời chào, danh sách trắng sản phẩm, lỗi CSDL/AI, giới hạn đầu vào đều chạy đúng thiết kế. |
| Chatbot AI gợi ý sản phẩm (hộp đen) | 38 test case; bộ 20 câu hỏi (4 nhóm) | **[điền: số đạt / không đạt / chưa kiểm thử]** | **[điền sau khi chạy bộ 20 câu: thời gian phản hồi TB, tỉ lệ gợi ý đúng, tỉ lệ bịa sản phẩm, số câu ngoài phạm vi bị từ chối đúng]** (mục 4.2.6). |

Qua kết quả thực thi test case của 6 use case (Chương 4), có thể thấy kiến trúc Java Web MVC kết hợp MySQL và AJAX đã vận hành được các luồng mua sắm của khách hàng và thao tác quản trị trên cửa hàng công nghệ Electro, tuy nhiên vẫn còn một số lỗi cần khắc phục và nhiều test case chưa được thực hiện. Ràng buộc phân quyền truy cập trang quản trị hoạt động đúng như thiết kế; các lỗi còn tồn tại (kiểm tra dữ liệu nhập, tìm kiếm theo từ khóa, kiểm tra tồn kho, tính tổng tiền có khuyến mãi, chống XSS) sẽ được nhóm sửa và kiểm thử lại.

Riêng với mô-đun Chatbot AI tư vấn sản phẩm, nhóm đã hoàn thành tích hợp: khung chat hiển thị trên mọi trang của cửa hàng, API `/api/chatbot` hoạt động, và dữ liệu gợi ý được lấy trực tiếp từ MySQL. Thiết kế hai bước (phân tích ý định rồi sinh câu trả lời trên dữ liệu đã truy xuất) cùng việc đối chiếu `productIds` với danh sách trắng giúp chatbot không thể hiển thị sản phẩm không có trong cửa hàng, dù mô hình có trả về ID sai. Các lỗi dịch vụ AI tạm thời được xử lý bằng cơ chế thử lại và model dự phòng.

Hạn chế hiện tại là mỗi câu hỏi cần hai lần gọi Gemini nên thời gian phản hồi phụ thuộc vào mạng và tải của dịch vụ; tìm kiếm sản phẩm dựa trên so khớp từ khóa (LIKE) nên chưa bắt tốt các từ đồng nghĩa. Nhóm định hướng tối ưu tốc độ (giới hạn max tokens, streaming, gộp hai lần gọi khi câu hỏi đơn giản) và nghiên cứu nâng cấp sang tìm kiếm ngữ nghĩa bằng Vector Database khi mở rộng hệ thống về sau.
