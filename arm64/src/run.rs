use std::arch::global_asm;
use std::ptr;
use std::sync::atomic::{AtomicU32, Ordering};

use crate::state::{MEMORY, State, WINDOW, byte_at};

pub enum Outcome {
    Done,
    Undefined,
    /// It wanted memory that is not there.
    Fault,
}

global_asm!(
    ".text",
    ".balign 16384",
    ".global samples_run",
    ".global samples_slot",
    ".global samples_recover",
    ".global samples_state",
    "samples_run:",
    "stp x29, x30, [sp, #-16]!",
    "stp x19, x20, [sp, #-16]!",
    "stp x21, x22, [sp, #-16]!",
    "stp x23, x24, [sp, #-16]!",
    "stp x25, x26, [sp, #-16]!",
    "stp x27, x28, [sp, #-16]!",
    "stp d8, d9, [sp, #-16]!",
    "stp d10, d11, [sp, #-16]!",
    "stp d12, d13, [sp, #-16]!",
    "stp d14, d15, [sp, #-16]!",
    "mov x9, sp",
    "str x9, [x0, #784]",
    "mrs x9, tpidr_el0",
    "str x9, [x0, #792]",
    "adr x9, samples_state",
    "str x0, [x9]",
    "ldr x9, [x0, #768]",
    "msr nzcv, x9",
    "msr fpsr, xzr",
    "msr fpcr, xzr",
    "add x9, x0, #256",
    "ld1 {{v0.2d, v1.2d, v2.2d, v3.2d}}, [x9], #64",
    "ld1 {{v4.2d, v5.2d, v6.2d, v7.2d}}, [x9], #64",
    "ld1 {{v8.2d, v9.2d, v10.2d, v11.2d}}, [x9], #64",
    "ld1 {{v12.2d, v13.2d, v14.2d, v15.2d}}, [x9], #64",
    "ld1 {{v16.2d, v17.2d, v18.2d, v19.2d}}, [x9], #64",
    "ld1 {{v20.2d, v21.2d, v22.2d, v23.2d}}, [x9], #64",
    "ld1 {{v24.2d, v25.2d, v26.2d, v27.2d}}, [x9], #64",
    "ld1 {{v28.2d, v29.2d, v30.2d, v31.2d}}, [x9], #64",
    "ldr x9, [x0, #248]",
    "mov sp, x9",
    "mov x30, x0",
    "ldp x0, x1, [x30]",
    "ldp x2, x3, [x30, #16]",
    "ldp x4, x5, [x30, #32]",
    "ldp x6, x7, [x30, #48]",
    "ldp x8, x9, [x30, #64]",
    "ldp x10, x11, [x30, #80]",
    "ldp x12, x13, [x30, #96]",
    "ldp x14, x15, [x30, #112]",
    "ldp x16, x17, [x30, #128]",
    "ldp x18, x19, [x30, #144]",
    "ldp x20, x21, [x30, #160]",
    "ldp x22, x23, [x30, #176]",
    "ldp x24, x25, [x30, #192]",
    "ldp x26, x27, [x30, #208]",
    "ldp x28, x29, [x30, #224]",
    "ldr x30, [x30, #240]",
    "samples_slot:",
    "nop",
    "msr tpidr_el0, x30",
    "ldr x30, samples_state",
    "stp x0, x1, [x30]",
    "stp x2, x3, [x30, #16]",
    "stp x4, x5, [x30, #32]",
    "stp x6, x7, [x30, #48]",
    "stp x8, x9, [x30, #64]",
    "stp x10, x11, [x30, #80]",
    "stp x12, x13, [x30, #96]",
    "stp x14, x15, [x30, #112]",
    "stp x16, x17, [x30, #128]",
    "stp x18, x19, [x30, #144]",
    "stp x20, x21, [x30, #160]",
    "stp x22, x23, [x30, #176]",
    "stp x24, x25, [x30, #192]",
    "stp x26, x27, [x30, #208]",
    "stp x28, x29, [x30, #224]",
    "mrs x0, tpidr_el0",
    "str x0, [x30, #240]",
    "mov x0, sp",
    "str x0, [x30, #248]",
    "mrs x0, nzcv",
    "str x0, [x30, #768]",
    "mrs x0, fpsr",
    "str x0, [x30, #776]",
    "add x0, x30, #256",
    "st1 {{v0.2d, v1.2d, v2.2d, v3.2d}}, [x0], #64",
    "st1 {{v4.2d, v5.2d, v6.2d, v7.2d}}, [x0], #64",
    "st1 {{v8.2d, v9.2d, v10.2d, v11.2d}}, [x0], #64",
    "st1 {{v12.2d, v13.2d, v14.2d, v15.2d}}, [x0], #64",
    "st1 {{v16.2d, v17.2d, v18.2d, v19.2d}}, [x0], #64",
    "st1 {{v20.2d, v21.2d, v22.2d, v23.2d}}, [x0], #64",
    "st1 {{v24.2d, v25.2d, v26.2d, v27.2d}}, [x0], #64",
    "st1 {{v28.2d, v29.2d, v30.2d, v31.2d}}, [x0], #64",
    "samples_recover:",
    "ldr x0, [x30, #792]",
    "msr tpidr_el0, x0",
    "ldr x0, [x30, #784]",
    "mov sp, x0",
    "msr fpcr, xzr",
    "ldp d14, d15, [sp], #16",
    "ldp d12, d13, [sp], #16",
    "ldp d10, d11, [sp], #16",
    "ldp d8, d9, [sp], #16",
    "ldp x27, x28, [sp], #16",
    "ldp x25, x26, [sp], #16",
    "ldp x23, x24, [sp], #16",
    "ldp x21, x22, [sp], #16",
    "ldp x19, x20, [sp], #16",
    "ldp x29, x30, [sp], #16",
    "ret",
    ".balign 8",
    "samples_state:",
    ".quad 0",
    ".balign 16384",
    ".text",
);

unsafe extern "C" {
    fn samples_run(state: *mut State);
    static mut samples_slot: u32;
    static samples_recover: u32;
    static samples_state: u64;
}

static SIGNAL: AtomicU32 = AtomicU32::new(0);

extern "C" fn recover(signal: i32, _: *mut libc::siginfo_t, context: *mut libc::c_void) {
    SIGNAL.store(signal as u32, Ordering::Relaxed);
    unsafe {
        let context = &mut (*context.cast::<libc::ucontext_t>()).uc_mcontext;
        context.regs[30] = samples_state;
        context.pc = &raw const samples_recover as u64;
    }
}

pub struct Runner;

impl Runner {
    pub fn new() -> Self {
        const STACK: usize = 1 << 16;
        const PAGE: usize = 16384;
        unsafe {
            let page = samples_run as *const () as usize & !(PAGE - 1);
            let all = libc::PROT_READ | libc::PROT_WRITE | libc::PROT_EXEC;
            assert_eq!(libc::mprotect(page as *mut _, PAGE, all), 0);
            let flags = libc::MAP_PRIVATE | libc::MAP_ANONYMOUS | libc::MAP_FIXED_NOREPLACE;
            let data = libc::PROT_READ | libc::PROT_WRITE;
            let memory = libc::mmap(MEMORY as *mut _, WINDOW, data, flags, -1, 0);
            assert_eq!(memory as u64, MEMORY);
            let stack = libc::stack_t {
                ss_sp: Box::leak(vec![0_u8; STACK].into_boxed_slice()).as_mut_ptr().cast(),
                ss_flags: 0,
                ss_size: STACK,
            };
            libc::sigaltstack(&stack, ptr::null_mut());
            for signal in [libc::SIGILL, libc::SIGSEGV, libc::SIGBUS, libc::SIGTRAP] {
                let mut action: libc::sigaction = std::mem::zeroed();
                action.sa_sigaction = recover as *const () as usize;
                action.sa_flags = libc::SA_SIGINFO | libc::SA_ONSTACK | libc::SA_NODEFER;
                libc::sigaction(signal, &action, ptr::null_mut());
            }
        }
        let runner = Self;
        runner.fill();
        runner
    }

    fn memory(&self) -> &mut [u8] {
        unsafe { std::slice::from_raw_parts_mut(MEMORY as *mut u8, WINDOW) }
    }

    fn fill(&self) {
        for (offset, byte) in self.memory().iter_mut().enumerate() {
            *byte = byte_at(offset);
        }
    }

    pub fn run(&mut self, word: u32, state: &mut State) -> Outcome {
        SIGNAL.store(0, Ordering::Relaxed);
        unsafe {
            let slot = &raw mut samples_slot;
            slot.write_volatile(word);
            std::arch::asm!(
                "dc cvau, {0}", "dsb ish", "ic ivau, {0}", "dsb ish", "isb",
                in(reg) slot,
            );
            samples_run(state);
        }
        match SIGNAL.load(Ordering::Relaxed) as i32 {
            0 => Outcome::Done,
            libc::SIGILL => Outcome::Undefined,
            _ => Outcome::Fault,
        }
    }

    /// The groups of sixteen bytes that are others than before.
    pub fn changes(&self) -> Vec<usize> {
        let memory = self.memory();
        (0..WINDOW)
            .step_by(16)
            .filter(|at| (0..16).any(|by| memory[at + by] != byte_at(at + by)))
            .collect()
    }

    pub fn byte(&self, offset: usize) -> u8 {
        self.memory()[offset]
    }

    pub fn restore(&self) {
        for at in self.changes() {
            for by in 0..16 {
                self.memory()[at + by] = byte_at(at + by);
            }
        }
    }
}
