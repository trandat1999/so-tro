package vn.sotro.service;

public enum ServiceType {

	/** Điện: tính theo chỉ số công tơ. Mỗi cơ sở tối đa một dịch vụ điện. */
	ELECTRIC,

	/** Nước: tính theo chỉ số đồng hồ. Mỗi cơ sở tối đa một dịch vụ nước. */
	WATER,

	/** Phí cố định theo phòng (rác, wifi, gửi xe...). */
	FIXED,

	/** Phí tính theo số người ở. */
	PER_PERSON;

	/** Loại dịch vụ tính theo chỉ số công tơ, mỗi cơ sở chỉ có một dịch vụ mỗi loại. */
	public boolean isMetered() {
		return this == ELECTRIC || this == WATER;
	}

}
