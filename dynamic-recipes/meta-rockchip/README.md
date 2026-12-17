# Xen on Rockchip arm64 boards

These recipes are used when meta-rockchip is in the layer stack. With
the `xen` distro feature and a machine whose SoC is listed in
`XEN_ROCKCHIP_SOCS` (default: `rk3399`), `xen-image-minimal` becomes a
bootable Xen Dom0 image:

- the kernel is built as a raw `Image` (Xen does not boot FIT images),
- the extlinux.conf entry is dropped so U-Boot standard boot runs
  `/boot/boot.scr` from `xen-rockchip-u-boot-scr`,
- no getty runs on the console UART, which Xen owns (logins are on hvc0),
- `xen`, the boot script and the host device tree are installed in /boot.

## Build

    MACHINE = "rock-pi-4b"
    INIT_MANAGER = "systemd"
    OE_FRAGMENTS += "meta-virtualization/xen-host"

    bitbake xen-image-minimal

Flash `xen-image-minimal-<machine>.rootfs.wic` to an SD card or eMMC.

Xen does not use the kernel FIT image that meta-rockchip builds by default.
To leave it out, also set `RK_KERNEL_FITIMAGE = "False"` in local.conf.

## Settings (xen-rockchip-u-boot-scr)

| Variable | Default | Meaning |
|---|---|---|
| `XEN_ROCKCHIP_DOM0_MEM` | `1024M` | Xen `dom0_mem=` |
| `XEN_ROCKCHIP_DTUART` | `serial2` | Xen console UART alias |
| `XEN_ROCKCHIP_XEN_EXTRA_ARGS` | empty | more Xen options, such as `dom0_max_vcpus=4 dom0_vcpus_pin` |
| `XEN_ROCKCHIP_DOM0_ROOT` | `${UBOOT_EXTLINUX_ROOT}` | Dom0 `root=` |
| `XEN_ROCKCHIP_DOM0_EXTRA_ARGS` | empty | more Dom0 kernel options |
| `XEN_ROCKCHIP_CPUPOOLS` | empty | boot-time cpupools, see the recipe; also adds `hmp-unsafe=true` and builds Xen with `CONFIG_BOOT_TIME_CPUPOOLS` and credit2 |

## Notes

- RK3399 is big.LITTLE (Cortex-A53 and Cortex-A72). Xen only starts the CPUs
  that match the boot CPU unless `hmp-unsafe=true` is given; with it, keep
  each domain's vCPUs on one core type, for example with cpupools.
- RK3399's GIC uses `#interrupt-cells = <4>`, which needs Xen commit
  641e838d1e ("xen/arm: Preserve host GIC #interrupt-cells for Dom0").
  The xen 4.21 and 4.22 recipes carry it as a backport.
- RK3399 has no Arm SMMU (only per-device Rockchip IOMMUs), so Dom0 is
  direct-mapped and device passthrough to DomUs is not available.
