def find_pair(numbers, target):
    """합이 target인 두 수의 인덱스를 반환한다."""
    seen = {}

    for index, number in enumerate(numbers):
        complement = target - number
        if complement in seen:
            return [seen[complement], index]
        seen[number] = index

    return []


def main():
    numbers = [2, 7, 11, 15]
    print(find_pair(numbers, 9))


if __name__ == "__main__":
    main()
