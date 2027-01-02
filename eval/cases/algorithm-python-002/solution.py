n = int(input())
numbers = list(map(int, input().split()))

seen = set()
duplicates = set()
for i in range(n - 1):
    number = numbers[i]
    if number in seen:
        duplicates.add(number)
    seen.add(number)

print(*sorted(duplicates))
