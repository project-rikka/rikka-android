//! Runs instructions on a real ARM64 processor and writes down what each does,
//! for the tests of Rikka's own processor in software.

mod run;
mod state;

use std::collections::HashMap;
use std::io::Write as _;

use run::{Outcome, Runner};
use state::{MEMORY, Random, State, WINDOW, byte_at};

const REGISTERS: u32 = 0x3ff | 0x1f << 16;
const SAMPLES: u64 = 60_000_000;
/// How often the same instruction is kept with other registers.
const MOST_OF_KIND: u32 = 10;
const MOST_WITH_FIELD: u32 = 1;
const MOST_UNDEFINED: usize = 3000;

/// Whether an instruction neither jumps nor calls the kernel, nor depends on
/// where it lies.
fn is_plain(word: u32) -> bool {
    let bits = |from: u32, len: u32| word >> from & ((1 << len) - 1);
    match bits(25, 4) {
        0b1000 | 0b1001 => bits(24, 5) != 0b10000,
        0b0101 | 0b1101 | 0b0111 | 0b1111 => true,
        0b0100 | 0b0110 | 0b1100 | 0b1110 => {
            let is_literal = bits(27, 3) == 0b011 && bits(24, 2) == 0;
            let fields = [bits(0, 5), bits(5, 5), bits(10, 5), bits(16, 5)];
            let is_apart = (0..4).all(|one| (0..one).all(|other| fields[one] != fields[other]));
            !is_literal && is_apart
        }
        _ => false,
    }
}

fn is_memory(word: u32) -> bool {
    word >> 27 & 1 != 0 && word >> 25 & 1 == 0 && word >> 28 & 1 == 0 || word >> 25 & 5 == 4
}

fn main() {
    let mut random = Random(0x5269_6b6b_6121);
    let mut runner = Runner::new();
    let mut kinds: HashMap<u32, u32> = HashMap::new();
    let mut fields: HashMap<u32, u32> = HashMap::new();
    let mut out = Vec::new();
    let (mut kept, mut undefined) = (0, 0);
    for seed in 0..SAMPLES {
        let word = random.next() as u32;
        if !is_plain(word) {
            continue;
        }
        let kind = word & !REGISTERS;
        let field = word & !0x3ff;
        if kinds.get(&kind).copied().unwrap_or(0) >= MOST_OF_KIND
            || fields.get(&field).copied().unwrap_or(0) >= MOST_WITH_FIELD
        {
            continue;
        }
        let before = State::new(seed as u32, word, is_memory(word));
        let mut after = before.clone();
        match runner.run(word, &mut after) {
            Outcome::Fault => {
                runner.restore();
                continue;
            }
            Outcome::Undefined if undefined >= MOST_UNDEFINED => continue,
            Outcome::Undefined => {
                undefined += 1;
                out.extend(word.to_le_bytes());
                out.extend((seed as u32).to_le_bytes());
                out.push(255);
                continue;
            }
            Outcome::Done => {}
        }
        // Constants make too many kinds of one instruction, so most are left out.
        let is_constant = matches!(word >> 25 & 15, 0b1000 | 0b1001);
        if is_constant && random.next() % 64 != 0 {
            runner.restore();
            continue;
        }
        *kinds.entry(kind).or_default() += 1;
        *fields.entry(field).or_default() += 1;
        let mut entries: Vec<Vec<u8>> = Vec::new();
        for index in 0..32 {
            if before.x[index] != after.x[index] {
                let mut entry = vec![index as u8];
                entry.extend(after.x[index].to_le_bytes());
                entries.push(entry);
            }
            if before.v[index] != after.v[index] {
                let mut entry = vec![32 + index as u8];
                entry.extend(after.v[index].to_le_bytes());
                entries.push(entry);
            }
        }
        if before.flags != after.flags {
            entries.push(vec![64, (after.flags >> 28) as u8]);
        }
        if after.fpsr >> 27 & 1 != 0 {
            entries.push(vec![65]);
        }
        for at in runner.changes() {
            let mut entry = vec![66];
            entry.extend((at as u32).to_le_bytes());
            entry.extend((0..16).map(|by| runner.byte(at + by)));
            entries.push(entry);
        }
        runner.restore();
        out.extend(word.to_le_bytes());
        out.extend((seed as u32).to_le_bytes());
        out.push(entries.len() as u8);
        out.extend(entries.concat());
        kept += 1;
    }
    let _ = (MEMORY, WINDOW, byte_at(0));
    eprintln!("{kept} instructions, {undefined} undefined, {} bytes", out.len());
    std::fs::File::create("samples.bin")
        .and_then(|mut file| file.write_all(&out))
        .expect("samples can be written");
}
