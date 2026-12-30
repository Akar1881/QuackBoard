use std::collections::VecDeque;

const MAX_UNDO_DEPTH: usize = 64;

/// Fast bounded undo stack for keyboard text actions (insert/delete/paste).
pub struct UndoStack {
    entries: VecDeque<String>,
}

impl UndoStack {
    pub fn new() -> Self {
        Self {
            entries: VecDeque::with_capacity(MAX_UNDO_DEPTH),
        }
    }

    pub fn push(&mut self, committed: String) {
        if committed.is_empty() {
            return;
        }
        if self.entries.len() >= MAX_UNDO_DEPTH {
            self.entries.pop_front();
        }
        self.entries.push_back(committed);
    }

    pub fn pop(&mut self) -> Option<String> {
        self.entries.pop_back()
    }

    pub fn clear(&mut self) {
        self.entries.clear();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn pushes_and_pops_lifo() {
        let mut s = UndoStack::new();
        s.push("hello".into());
        s.push(" world".into());
        assert_eq!(s.pop().as_deref(), Some(" world"));
        assert_eq!(s.pop().as_deref(), Some("hello"));
        assert_eq!(s.pop(), None);
    }
}
