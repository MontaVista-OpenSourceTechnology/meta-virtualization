SUMMARY = "U-Boot boot script that starts Xen and Dom0 on Rockchip arm64 boards"
DESCRIPTION = "Builds /boot/boot.scr for U-Boot standard boot. The script loads \
the host device tree, the Xen hypervisor and the Dom0 kernel from the root \
partition, adds the Xen /chosen properties (and optional boot-time cpupools) \
and starts Xen."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

# SoCs on which this has been booted. Add more in XEN_ROCKCHIP_SOCS.
COMPATIBLE_MACHINE = "^(${@'|'.join((d.getVar('XEN_ROCKCHIP_SOCS') or 'rk3399').split())})$"

DEPENDS = "u-boot-mkimage-native"
INHIBIT_DEFAULT_DEPS = "True"

SRC_URI = "file://boot.cmd.xen.in"
S = "${UNPACKDIR}"

inherit deploy

# Host device tree, as installed in /boot by kernel-devicetree
XEN_ROCKCHIP_DTB ??= "${@os.path.basename(d.getVar('KERNEL_DEVICETREE').split()[0])}"

# Load addresses. Rockchip DRAM starts at 0; U-Boot's ${fdt_addr_r} is used
# for the device tree.
XEN_ROCKCHIP_XEN_ADDR ??= "0x00800000"
XEN_ROCKCHIP_DOM0_ADDR ??= "0x0a000000"

# Xen command line. Rockchip boards use UART2 (alias serial2) as console;
# Xen keeps the baud rate U-Boot set up.
XEN_ROCKCHIP_DTUART ??= "serial2"
XEN_ROCKCHIP_DOM0_MEM ??= "1024M"
XEN_ROCKCHIP_XEN_EXTRA_ARGS ??= ""
XEN_ROCKCHIP_XEN_BOOTARGS ??= "console=dtuart dtuart=${XEN_ROCKCHIP_DTUART} dom0_mem=${XEN_ROCKCHIP_DOM0_MEM} ${@'hmp-unsafe=true' if d.getVar('XEN_ROCKCHIP_CPUPOOLS') else ''} ${XEN_ROCKCHIP_XEN_EXTRA_ARGS}"

# Dom0 Linux command line. clk_ignore_unused stops Dom0 from gating the
# console UART clocks: Xen owns that UART and hides its node from Dom0.
XEN_ROCKCHIP_DOM0_ROOT ??= "${@d.getVar('UBOOT_EXTLINUX_ROOT') or 'root=PARTLABEL=rootfsA'}"
XEN_ROCKCHIP_DOM0_EXTRA_ARGS ??= ""
XEN_ROCKCHIP_DOM0_BOOTARGS ??= "console=hvc0 earlycon=xenboot clk_ignore_unused ${XEN_ROCKCHIP_DOM0_ROOT} rootwait rw ${XEN_ROCKCHIP_DOM0_EXTRA_ARGS}"

# Optional boot-time cpupools, as a
# space-separated list of <name>:<scheduler>:<cpu node path>[,<cpu node path>...]
# The pool holding the boot CPU becomes Pool-0, where Dom0 runs. Example for a
# RK3399 with the A53s for Dom0 and the A72s for guests:
#   XEN_ROCKCHIP_CPUPOOLS = "a53:credit2:/cpus/cpu@0,/cpus/cpu@1,/cpus/cpu@2,/cpus/cpu@3 \
#                            a72:credit2:/cpus/cpu@100,/cpus/cpu@101"
XEN_ROCKCHIP_CPUPOOLS ??= ""

def xen_rockchip_cpupool_cmds(d):
    """U-Boot commands that add one /chosen xen,cpupool node per pool."""
    lines = []
    n = 0
    for pool in (d.getVar('XEN_ROCKCHIP_CPUPOOLS') or '').split():
        parts = pool.split(':')
        if len(parts) != 3 or not parts[0] or not parts[2]:
            bb.fatal("XEN_ROCKCHIP_CPUPOOLS: bad entry '%s', want <name>:<sched>:<cpu path>[,...]" % pool)
        name, sched, cpus = parts
        node = "/chosen/cpupool-%s" % name
        refs = []
        for cpu in cpus.split(','):
            var = "xen_cpu%d" % n
            n += 1
            lines.append("fdt get value %s %s phandle" % (var, cpu))
            refs.append("${%s}" % var)
        lines.append("fdt mknode /chosen cpupool-%s" % name)
        lines.append('fdt set %s compatible "xen,cpupool"' % node)
        lines.append("fdt set %s cpupool-cpus <%s>" % (node, " ".join(refs)))
        if sched:
            lines.append('fdt set %s cpupool-sched "%s"' % (node, sched))
    return "\n".join(lines)

python do_configure() {
    src = os.path.join(d.getVar('S'), 'boot.cmd.xen.in')
    with open(src) as f:
        cmd = f.read()
    subst = {
        '@@XEN_DTB@@': d.getVar('XEN_ROCKCHIP_DTB'),
        '@@XEN_ADDR@@': d.getVar('XEN_ROCKCHIP_XEN_ADDR'),
        '@@DOM0_ADDR@@': d.getVar('XEN_ROCKCHIP_DOM0_ADDR'),
        '@@XEN_BOOTARGS@@': ' '.join(d.getVar('XEN_ROCKCHIP_XEN_BOOTARGS').split()),
        '@@DOM0_BOOTARGS@@': ' '.join(d.getVar('XEN_ROCKCHIP_DOM0_BOOTARGS').split()),
        '@@CPUPOOLS@@': xen_rockchip_cpupool_cmds(d),
    }
    for k, v in subst.items():
        cmd = cmd.replace(k, v)
    with open(os.path.join(d.getVar('B'), 'boot.cmd'), 'w') as f:
        f.write(cmd)
}
do_configure[vardeps] += "XEN_ROCKCHIP_DTB XEN_ROCKCHIP_XEN_ADDR XEN_ROCKCHIP_DOM0_ADDR \
    XEN_ROCKCHIP_XEN_BOOTARGS XEN_ROCKCHIP_DOM0_BOOTARGS XEN_ROCKCHIP_CPUPOOLS"

do_compile() {
    mkimage -A ${@oe.kernel.map_uboot_arch(d)} -T script -C none -n "Xen boot script" \
        -d ${B}/boot.cmd ${B}/boot.scr
}

do_install() {
    install -d ${D}/boot
    install -m 0644 ${B}/boot.scr ${D}/boot/boot.scr
}

do_deploy() {
    install -m 0644 ${B}/boot.scr ${DEPLOYDIR}/boot.scr-xen
}
addtask deploy after do_compile before do_build

FILES:${PN} = "/boot/boot.scr"
PACKAGE_ARCH = "${MACHINE_ARCH}"
