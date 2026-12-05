"""FR-20 evaluation of one batch; the code lives in tools/evaluation.py (docs/08 section 3.5)."""

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "tools"))

from evaluation import main  # noqa: E402

if __name__ == "__main__":
    sys.exit(main())
