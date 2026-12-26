from solution import find_pair


def check_example():
    numbers = [3, 1, 4, 2]
    result = find_pair(numbers, 5)
    assert sum(numbers[i] for i in result) == 5


if __name__ == "__main__":
    check_example()
