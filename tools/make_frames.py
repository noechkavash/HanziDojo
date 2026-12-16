"""Generate data/frames.json: Chinese sentence frames (e.g. 是……的) with 3 example sentences each.
Frame characters are marked with {braces} in the sentences. Pinyin comes from pypinyin.
Run with the venv python that has pypinyin:  python tools/make_frames.py
All sentences/translations are written by Claude and should be reviewed by a native speaker."""
import json, re
from pathlib import Path
from pypinyin import pinyin, Style

ROOT = Path(__file__).resolve().parent.parent

# (display, [(sentence, english) x3])
FRAMES = [
 ('是……的', [('他{是}昨天来{的}。', 'He came yesterday (it was yesterday that he came).'), ('我{是}坐飞机来{的}。', 'I came by plane (it was by plane that I came).'), ('你{是}在哪儿学汉语{的}？', 'Where was it that you learned Chinese?')]),
 ('连……都', [('{连}小孩子{都}知道这件事。', 'Even a small child knows about this.'), ('他太忙了，{连}饭{都}没吃。', 'He was so busy that he did not even eat.'), ('这个字{连}老师{都}不认识。', 'Even the teacher does not know this character.')]),
 ('越……越……', [('雨{越}下{越}大。', 'The rain is getting heavier and heavier.'), ('汉语{越}学{越}有意思。', 'The more you study Chinese, the more interesting it gets.'), ('他{越}说{越}快。', 'The more he talks, the faster he goes.')]),
 ('不但……而且……', [('她{不但}聪明，{而且}很努力。', 'She is not only smart but also hardworking.'), ('这家饭馆{不但}好吃，{而且}便宜。', 'This restaurant is not only tasty but also cheap.'), ('他{不但}会说汉语，{而且}会写汉字。', 'He can not only speak Chinese but also write characters.')]),
 ('虽然……但是……', [('{虽然}天气很冷，{但是}我们还是去了。', 'Although it was cold, we went anyway.'), ('他{虽然}年纪小，{但是}懂很多。', 'Although he is young, he understands a lot.'), ('{虽然}很累，{但是}很高兴。', 'Although I am tired, I am very happy.')]),
 ('因为……所以……', [('{因为}下雨，{所以}我没出门。', 'Because it rained, I did not go out.'), ('{因为}他生病了，{所以}今天没来。', 'Because he is sick, he did not come today.'), ('{因为}我喜欢中国文化，{所以}学汉语。', 'Because I like Chinese culture, I study Chinese.')]),
 ('如果……就……', [('{如果}明天下雨，我{就}不去了。', 'If it rains tomorrow, I will not go.'), ('{如果}你有时间，{就}来我家吧。', 'If you have time, come to my place.'), ('{如果}不懂，{就}问老师。', 'If you do not understand, ask the teacher.')]),
 ('只要……就……', [('{只要}努力，{就}能成功。', 'As long as you work hard, you can succeed.'), ('{只要}你想学，我{就}教你。', 'As long as you want to learn, I will teach you.'), ('{只要}有时间，他{就}去跑步。', 'Whenever he has time, he goes running.')]),
 ('只有……才……', [('{只有}多练习，你{才}能说好汉语。', 'Only by practicing a lot can you speak Chinese well.'), ('{只有}你{才}能帮我。', 'Only you can help me.'), ('{只有}睡够了，我{才}有精神。', 'Only when I have slept enough do I have energy.')]),
 ('一边……一边……', [('他{一边}吃饭，{一边}看电视。', 'He watches TV while eating.'), ('我们{一边}走{一边}聊。', 'We chat as we walk.'), ('她{一边}唱歌，{一边}跳舞。', 'She sings and dances at the same time.')]),
 ('先……再……', [('你{先}洗手，{再}吃饭。', 'Wash your hands first, then eat.'), ('我们{先}去超市，{再}回家。', 'We will go to the supermarket first, then go home.'), ('请{先}想一想，{再}回答。', 'Please think first, then answer.')]),
 ('一……就……', [('他{一}到家{就}睡觉了。', 'As soon as he got home he went to sleep.'), ('我{一}看{就}懂了。', 'I understood it as soon as I saw it.'), ('{一}下课，学生们{就}跑出去了。', 'As soon as class ended, the students ran out.')]),
 ('不是……而是……', [('他{不是}老师，{而是}医生。', 'He is not a teacher but a doctor.'), ('这{不是}我的错，{而是}他的错。', 'This is not my fault but his.'), ('我{不是}不想去，{而是}没时间。', 'It is not that I do not want to go, but that I have no time.')]),
 ('除了……以外', [('{除了}苹果{以外}，我什么水果都喜欢。', 'Apart from apples, I like every fruit.'), ('{除了}他{以外}，大家都来了。', 'Everyone came except him.'), ('{除了}汉语{以外}，她还学日语。', 'Besides Chinese, she also studies Japanese.')]),
 ('比……更', [('今天{比}昨天{更}冷。', 'Today is even colder than yesterday.'), ('他{比}我{更}高。', 'He is even taller than I am.'), ('这本书{比}那本{更}有意思。', 'This book is even more interesting than that one.')]),
 ('跟……一样', [('我{跟}他{一样}高。', 'I am as tall as he is.'), ('这个{跟}那个{一样}贵。', 'This one is as expensive as that one.'), ('他说汉语{跟}中国人{一样}好。', 'He speaks Chinese as well as a Chinese person.')]),
 ('从……到……', [('我{从}早上{到}晚上都在工作。', 'I work from morning until night.'), ('{从}北京{到}上海坐火车要五个小时。', 'From Beijing to Shanghai by train takes five hours.'), ('{从}一{到}十，你会数吗？', 'Can you count from one to ten?')]),
 ('离……远', [('学校{离}我家不{远}。', 'The school is not far from my home.'), ('超市{离}这儿很{远}。', 'The supermarket is far from here.'), ('你家{离}公司{远}吗？', 'Is your home far from the company?')]),
 ('又……又……', [('这个菜{又}好吃{又}便宜。', 'This dish is both tasty and cheap.'), ('她{又}聪明{又}漂亮。', 'She is both smart and pretty.'), ('天气{又}冷{又}湿。', 'The weather is both cold and damp.')]),
 ('既……又……', [('他{既}会唱歌，{又}会跳舞。', 'He can both sing and dance.'), ('这里{既}安静{又}干净。', 'This place is both quiet and clean.'), ('她{既}是我的老师，{又}是我的朋友。', 'She is both my teacher and my friend.')]),
 ('不仅……还……', [('她{不仅}会说英语，{还}会说法语。', 'She can speak not only English but also French.'), ('这{不仅}是你的问题，{还}是我的问题。', 'This is not only your problem but also mine.'), ('他{不仅}聪明，{还}很努力。', 'He is not only smart but also hardworking.')]),
 ('刚……就……', [('我{刚}到家，{就}下雨了。', 'I had just gotten home when it started to rain.'), ('他{刚}坐下，{就}有人敲门。', 'He had just sat down when someone knocked.'), ('她{刚}起床，{就}接到电话。', 'She had just gotten up when she got a call.')]),
 ('要是……就……', [('{要是}你不去，我{就}一个人去。', 'If you do not go, I will go by myself.'), ('{要是}累了，{就}休息一下。', 'If you are tired, take a rest.'), ('{要是}有问题，{就}给我打电话。', 'If you have a problem, call me.')]),
 ('再……也……', [('这个问题{再}难，我们{也}要解决。', 'However hard this problem is, we must solve it.'), ('你{再}不来，我{也}要走了。', 'If you still do not come, I am leaving anyway.'), ('天气{再}冷，他{也}坚持跑步。', 'No matter how cold it is, he keeps running.')]),
 ('不管……都……', [('{不管}天气怎么样，我{都}去跑步。', 'No matter what the weather is, I go running.'), ('{不管}多难，他{都}不放弃。', 'No matter how hard it is, he does not give up.'), ('{不管}你去不去，我{都}去。', 'Whether or not you go, I am going.')]),
 ('无论……都……', [('{无论}你说什么，他{都}不听。', 'No matter what you say, he will not listen.'), ('{无论}多晚，我{都}等你。', 'No matter how late, I will wait for you.'), ('{无论}谁，{都}可以参加。', 'Anyone at all may take part.')]),
 ('即使……也……', [('{即使}下雨，我们{也}要去。', 'Even if it rains, we will go.'), ('{即使}很贵，他{也}买了。', 'Even though it was expensive, he bought it.'), ('{即使}你不说，我{也}知道。', 'Even if you do not say it, I know.')]),
 ('宁可……也不……', [('我{宁可}饿着，{也不}吃这个。', 'I would rather go hungry than eat this.'), ('他{宁可}走路，{也不}坐公共汽车。', 'He would rather walk than take the bus.'), ('她{宁可}少睡觉，{也不}放弃学习。', 'She would rather sleep less than give up studying.')]),
 ('与其……不如……', [('{与其}坐车，{不如}走路。', 'Rather than take a car, you might as well walk.'), ('{与其}等他，{不如}自己去。', 'Rather than wait for him, you might as well go yourself.'), ('{与其}抱怨，{不如}想办法。', 'Rather than complain, you might as well think of a solution.')]),
 ('由于……因此……', [('{由于}天气不好，{因此}比赛取消了。', 'Because the weather was bad, the match was cancelled.'), ('{由于}他很努力，{因此}成绩很好。', 'Because he works hard, his grades are good.'), ('{由于}路上堵车，我们{因此}迟到了。', 'Because of the traffic, we were late.')]),
 ('对……来说', [('{对}我{来说}，汉字很难。', 'For me, Chinese characters are hard.'), ('{对}学生{来说}，时间很宝贵。', 'For students, time is precious.'), ('{对}他{来说}，这很容易。', 'For him, this is easy.')]),
 ('是……还是……', [('你{是}喝茶{还是}喝咖啡？', 'Do you want tea or coffee?'), ('他{是}老师{还是}学生？', 'Is he a teacher or a student?'), ('我们{是}今天去{还是}明天去？', 'Shall we go today or tomorrow?')]),
 ('一……也不……', [('我{一}句英语{也}不会说。', 'I cannot speak a single word of English.'), ('他{一}点儿{也}不累。', 'He is not tired at all.'), ('房间里{一}个人{也}没有。', 'There is not a single person in the room.')]),
 ('好像……似的', [('他{好像}没听见{似的}。', 'He acts as if he did not hear.'), ('天{好像}要下雨{似的}。', 'It looks as if it is going to rain.'), ('她{好像}很累{似的}。', 'She seems very tired.')]),
 ('越来越……', [('天气{越来越}冷了。', 'The weather is getting colder and colder.'), ('他{越来越}喜欢汉语了。', 'He likes Chinese more and more.'), ('这个城市{越来越}大。', 'This city is getting bigger and bigger.')]),
 ('不得不……', [('我{不得不}早起。', 'I have no choice but to get up early.'), ('他{不得不}离开。', 'He had no choice but to leave.'), ('下雨了，我们{不得不}取消比赛。', 'It rained, so we had to cancel the match.')]),
 ('一直……到……', [('我{一直}等{到}十点。', 'I waited until ten o\'clock.'), ('他{一直}工作{到}很晚。', 'He worked until very late.'), ('雨{一直}下{到}早上。', 'The rain kept falling until morning.')]),
 ('正在……呢', [('他{正在}看书{呢}。', 'He is reading right now.'), ('我们{正在}开会{呢}。', 'We are in a meeting right now.'), ('孩子们{正在}玩游戏{呢}。', 'The children are playing a game right now.')]),
 ('非……不可', [('我{非}去{不可}。', 'I absolutely must go.'), ('这件事{非}他来做{不可}。', 'Only he can do this; it has to be him.'), ('想学好汉语，{非}多练习{不可}。', 'To learn Chinese well, you have to practice a lot.')]),
 ('难道……吗', [('{难道}你不知道{吗}？', 'Don\'t you know?'), ('{难道}他没告诉你{吗}？', 'Didn\'t he tell you?'), ('{难道}这不是你的书{吗}？', 'Isn\'t this your book?')]),
]

def parse(sentence):
    """Return (plain sentence, frame chars, gapped sentence)."""
    plain = sentence.replace('{', '').replace('}', '')
    frame, gapped, inside, pos = [], '', False, []
    n = 0
    for ch in sentence:
        if ch == '{': inside = True
        elif ch == '}': inside = False
        elif inside: frame.append(ch); gapped += '＿'; pos.append(n); n += 1
        else: gapped += ch; n += 1
    return plain, ''.join(frame), gapped, pos

def sentence_furigana(text):
    py = pinyin(text, style=Style.TONE, errors=lambda c: list(c), heteronym=False)
    out = []; i = 0
    for ch in text:
        if '一' <= ch <= '鿿':
            out.append({'t': ch, 'a': py[i][0]})
        else:
            out.append({'t': ch})
        i += 1
    return out

frames = []
for display, sents in FRAMES:
    chars = None; items = []; cpy = None
    for s, en in sents:
        plain, fchars, gapped, pos = parse(s)
        fur = sentence_furigana(plain)
        if chars is None: chars = fchars; cpy = [fur[i]['a'] for i in pos]
        assert fchars == chars, (display, s, fchars, chars)
        items.append({'full': plain, 'gapped': gapped, 'english': en, 'furigana': fur})
    frames.append({'display': display, 'chars': chars,
                   'pinyin': cpy, 'sentences': items})
json.dump(frames, open(ROOT / 'data/frames.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print(len(frames), 'frames,', sum(len(f['sentences']) for f in frames), 'sentences')
