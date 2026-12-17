# Xen on Rockchip (arm64) settings
#
# Included from meta-virt-xen.inc when the "xen" distro feature is enabled,
# meta-rockchip is in the layer stack and the machine's SoC is listed in
# XEN_ROCKCHIP_SOCS.

# Xen on Arm boots Dom0 and DomU from a raw arm64 Image.
KERNEL_IMAGETYPE = "Image"

# U-Boot's standard boot (bootstd) tries extlinux.conf before boot scripts,
# so the extlinux entry has to go for the Xen boot.scr to be used.
UBOOT_EXTLINUX = "0"
MACHINE_ESSENTIAL_EXTRA_RDEPENDS:remove = "u-boot-extlinux"

# Xen takes the console UART (console=dtuart) and hides it from Dom0, so no
# getty may run on it. Dom0 and DomU get their login on hvc0 from xen-tools.
# Only the getty recipes are changed: SERIAL_CONSOLES still feeds
# RK_CONSOLE_BAUD/RK_CONSOLE_DEVICE for TF-A and U-Boot.
SERIAL_CONSOLES:pn-sysvinit-inittab = ""
SERIAL_CONSOLES:pn-systemd-serialgetty = ""

# The Dom0 root filesystem image carries the hypervisor, the boot script and
# the host device tree; U-Boot bootstd finds /boot/boot.scr on that partition.
IMAGE_INSTALL:append:pn-xen-image-minimal = " xen xen-rockchip-u-boot-scr kernel-devicetree"
