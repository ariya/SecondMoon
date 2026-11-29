# Strings

Strings are mostly for the Driver Hub: a label next to a value, a formatted
number, or a message when something goes wrong.

Write a string in double or single quotes. Inside, `\"` is a quote, `\\` a
backslash, `\n` a new line and `\t` a tab:

```lua
> "say \"hi\""
say "hi"
> print("power\t0.5")
power	0.5
```

## Joining

`..` joins two strings. A number is turned into text on the way:

```lua
> "power " .. 0.54
power 0.54
> 1 .. 2 .. 3
123
```

`nil`, `true` and tables are not turned into text by `..`. Use `tostring`
for them:

```lua
> "x" .. nil
stdin:1: attempt to concatenate a nil value
> "x" .. tostring(nil)
xnil
```

`print` and [`telemetry.add_line`](../robot/telemetry.md) take several values
and turn each one into text themselves, so you often don't need `..` at all.

## Length

`#` gives the number of characters:

```lua
> #"drive"
5
```

## string.format

`string.format` takes a pattern and fills in the values. It is the way to
choose how many decimals a number shows:

```lua
> string.format("%.2f", 1.234)
1.23
> string.format("x=%.1f y=%.1f", 1, 2)
x=1.0 y=2.0
```

| Pattern | Shows | Example |
| --- | --- | --- |
| `%.2f` | A number with 2 decimals | `1.23` |
| `%d` | A whole number (the fraction is cut off) | `3` |
| `%5.1f` | A number 5 characters wide, with 1 decimal | `  3.1` |
| `%s` | Any value, as `tostring` shows it | `{1, 2}` |
| `%q` | A string in quotes | `"Bolt"` |
| `%%` | A `%` sign | `%` |

```lua
> string.format("%d pieces", 3)
3 pieces
> string.format("%s and %s", "a", {1, 2})
a and {1, 2}
> string.format("%d%%", 50)
50%
```

## Parts of a string

`string.sub(s, i, j)` takes the characters from position `i` to `j`. The
first character is at 1, and a negative position counts from the end:

```lua
> string.sub("Second Moon", 1, 6)
Second
> string.sub("Second Moon", 8)
Moon
> string.sub("Second Moon", -4)
Moon
```

## Changing case and repeating

```lua
> string.upper("ab")
AB
> string.lower("AB")
ab
> string.rep("-", 10)
----------
> string.reverse("abc")
cba
```

## Finding text

`string.find(s, text, 1, true)` looks for `text` in `s`, starting at position
1. It gives where the text starts and ends, or `nil` when it is not there:

```lua
> string.find("front_left_drive", "left", 1, true)
7	10
> string.find("front_left_drive", "arm", 1, true)
nil
```

The `true` at the end means "plain text". Second Moon has no string patterns,
so `string.find` only ever searches for plain text. A search for text without
special characters works without the last two arguments, but a search for
text with one of `^ $ * + ? . ( [ % -` needs them:

```lua
> string.find("left drive", "drive")
6	10
> string.find("left-drive", "-")
stdin:1: string.find: patterns are not supported, so pass true as the 4th argument to search for plain text, e.g. string.find(s, "-", 1, true)
> string.find("left-drive", "-", 1, true)
5	5
```

## Methods

Each `string` function can also be called on the string itself with `:`.
`name:upper()` is short for `string.upper(name)`:

```lua
> name = "left_drive"
> name:upper()
LEFT_DRIVE
> name:sub(1, 4)
left
> name:find("_", 1, true)
5	5
```

## tostring and tonumber

`tostring` turns any value into text, as `print` shows it. `tonumber` turns
text into a number, and gives `nil` when the text is not a number, so a bad
reading does not stop your code:

```lua
> tostring(0.5)
0.5
> tostring({1, 2})
{1, 2}
> tonumber("3.5")
3.5
> tonumber("3.5x")
nil
```
