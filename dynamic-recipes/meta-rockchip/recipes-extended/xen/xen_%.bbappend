FILESEXTRAPATHS:prepend := "${THISDIR}/files:"
SRC_URI += "${@'file://xen-rockchip-cpupools.cfg' if d.getVar('XEN_ROCKCHIP_CPUPOOLS') else ''}"
