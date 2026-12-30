#!/usr/bin/env bash
set -euo pipefail

DEFAULT_PORT=30000
DEFAULT_TURNS=1000
MAX_TURNS=1000
DEFAULT_DURATION=5m
MAX_DURATION_SECONDS=10800
DEFAULT_TIMEOUT_MINUTES=180

usage() {
    cat <<'USAGE'
Usage:
  sc/run.sh USER[:PASSWORD]@HOST[:PORT] [--turns=N] [--duration=N[s|m|h]] [--timeout-minutes=N] [--model=PROVIDER/MODEL[#VARIANT]|CHOOSE] [--prompt-file=PATH] [--mcp=python|ondra]

Examples:
  sc/run.sh OndraBot@luanti.example --duration=10m --model=opencode/gpt-6-luna#high
  sc/run.sh OndraBot@luanti.example --model=CHOOSE
  sc/run.sh OndraBot@luanti.example --mcp=ondra --prompt-file=prompts/luanti-zizka-ch.md
  sc/run.sh OndraBot@luanti.example --prompt-file=prompts/gathering.md
  sc/run.sh 'OndraBot:secret@luanti.example:30000'

If PASSWORD is omitted or empty, the script prompts for it without echoing.
IPv6 addresses must be bracketed, e.g. OndraBot@[::1]:30000.
USAGE
}

fail() {
    printf 'Error: %s\n' "$*" >&2
    exit 2
}

if (($# == 0)) || [[ $1 == --help || $1 == -h ]]; then
    usage
    exit "$(( $# == 0 ))"
fi

endpoint=$1
shift
[[ $endpoint == *@* ]] || fail 'connection must be USER[:PASSWORD]@HOST[:PORT]'

user_info=${endpoint%@*}
server=${endpoint##*@}
[[ -n $server ]] || fail 'host cannot be empty'

username=${user_info%%:*}
if [[ $user_info == *:* ]]; then
    password=${user_info#*:}
else
    password=
fi
[[ $username =~ ^[A-Za-z0-9_-]{1,20}$ ]] || fail 'user must be 1..20 letters, numbers, underscores, or hyphens (or auto: derived from --model)'

host=$server
port=$DEFAULT_PORT
if [[ $server == \[* ]]; then
    suffix=${server#*]}
    [[ $suffix != "$server" ]] || fail 'invalid bracketed IPv6 host'
    host=${server%%]*}
    host=${host#\[}
    [[ $host == *:* ]] || fail 'brackets are only for IPv6 addresses'
    if [[ -n $suffix ]]; then
        [[ $suffix == :* ]] || fail 'expected :PORT after bracketed IPv6 host'
        port=${suffix#:}
    fi
elif [[ $server == *:* ]]; then
    host=${server%:*}
    port=${server##*:}
    [[ $host != *:* ]] || fail 'IPv6 addresses must be enclosed in brackets'
fi

[[ -n $host && $host =~ ^[A-Za-z0-9._:%-]+$ ]] || fail 'invalid host'
[[ $port =~ ^[0-9]{1,5}$ ]] || fail 'port must be a number from 1 to 65535'
port_number=$((10#$port))
((port_number >= 1 && port_number <= 65535)) || fail 'port must be from 1 to 65535'

turns=$DEFAULT_TURNS
duration=$DEFAULT_DURATION
timeout_minutes=$DEFAULT_TIMEOUT_MINUTES
model=
prompt_file=
mcp=
opencode_bin=${OPENCODE_BIN:-opencode}
for option in "$@"; do
    case $option in
        --turns=*) turns=${option#*=} ;;
        --duration=*) duration=${option#*=} ;;
        --timeout-minutes=*) timeout_minutes=${option#*=} ;;
        --model=*) model=${option#*=} ;;
        --prompt-file=*)
            prompt_file=${option#*=}
            [[ -n $prompt_file ]] || fail '--prompt-file cannot be empty'
            ;;
        --mcp=*)
            mcp=${option#*=}
            [[ $mcp == python || $mcp == ondra ]] || fail '--mcp must be python or ondra'
            ;;
        --opencode=*) opencode_bin=${option#*=} ;;
        --help|-h)
            usage
            exit 0
            ;;
        *)
            fail "unknown option: $option (use --name=value)"
            ;;
    esac
done

[[ $turns =~ ^[0-9]{1,4}$ ]] || fail '--turns must be a number from 1 to 1000'
turns_number=$((10#$turns))
((turns_number >= 1 && turns_number <= MAX_TURNS)) || fail '--turns must be from 1 to 1000'

[[ $duration =~ ^([0-9]+)([smh])$ ]] \
    || fail '--duration must be a positive whole number followed by s, m, or h'
duration_amount_text=${BASH_REMATCH[1]}
duration_unit=${BASH_REMATCH[2]}
[[ ${#duration_amount_text} -le 9 ]] || fail '--duration number is too large'
duration_amount=$((10#$duration_amount_text))
((duration_amount > 0)) || fail '--duration must be greater than 0'
case $duration_unit in
    s) duration_multiplier=1 ;;
    m) duration_multiplier=60 ;;
    h) duration_multiplier=3600 ;;
esac
((duration_amount <= MAX_DURATION_SECONDS / duration_multiplier)) \
    || fail '--duration cannot exceed 180 minutes'
duration_seconds=$((duration_amount * duration_multiplier))
duration="${duration_amount}${duration_unit}"

[[ $timeout_minutes =~ ^[0-9]{1,3}$ ]] || fail '--timeout-minutes must be a number from 1 to 180'
timeout_number=$((10#$timeout_minutes))
((timeout_number >= 1 && timeout_number <= DEFAULT_TIMEOUT_MINUTES)) || fail '--timeout-minutes must be from 1 to 180'
[[ -z $model || $model =~ ^[A-Za-z0-9._:/+#-]+$ ]] || fail 'invalid model name'
[[ -n $opencode_bin ]] || fail '--opencode cannot be empty'

if [[ -z $password ]]; then
    password=${LUANTI_PASSWORD:-}
fi
if [[ -z $password ]]; then
    [[ -r /dev/tty ]] || fail 'password is missing and no interactive terminal is available'
    IFS= read -r -s -p "Password for ${username}@${host}: " password </dev/tty \
        || fail 'could not read password'
    printf '\n' >/dev/tty
fi
[[ -n $password ]] || fail 'password cannot be empty'

script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
export LUANTI_USER=$username
export LUANTI_PASSWORD=$password
export OPENCODE_BIN=$opencode_bin

exec_args="--host=$host --port=$port_number --user=$username --turns=$turns_number --duration=$duration --timeout-minutes=$timeout_number"
if [[ -n $model ]]; then
    exec_args+=" --model=$model"
fi
if [[ -n $mcp ]]; then
    exec_args+=" --mcp=$mcp"
fi
if [[ -n $prompt_file ]]; then
    quoted_prompt_file=${prompt_file//\\/\\\\}
    quoted_prompt_file=${quoted_prompt_file//\"/\\\"}
    exec_args+=" --prompt-file=\"$quoted_prompt_file\""
fi

cd -- "$script_dir"
exec mvn -Dexec.args="$exec_args" compile exec:java
