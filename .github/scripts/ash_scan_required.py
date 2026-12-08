import subprocess
import sys


def scan_required(paths):
    return not paths or any(not path.endswith(b".md") for path in paths)


def main():
    if len(sys.argv) != 2 or not sys.argv[1]:
        raise ValueError("A pull request base commit is required")
    diff = subprocess.run(
        ["git", "diff", "--name-only", "-z", "--no-renames", sys.argv[1], "HEAD", "--"],
        check=True,
        stdout=subprocess.PIPE,
    )
    paths = [path for path in diff.stdout.split(b"\0") if path]
    print(str(scan_required(paths)).lower())


if __name__ == "__main__":
    main()
