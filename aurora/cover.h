#pragma once
#include <QtGui>
#include <QtEndian>

// Files can be large. Read only the metadata prefix and decode scaled artwork.
namespace Art {
inline QImage decode(QByteArray bytes) {
    QBuffer buffer(&bytes);
    buffer.open(QIODevice::ReadOnly);
    QImageReader reader(&buffer);
    const auto size=reader.size();
    if(!size.isValid() || size.width()>16000 || size.height()>16000 ||
       qint64(size.width())*size.height()>32000000) return {};
    if (size.width()>768 || size.height()>768)
        reader.setScaledSize(size.scaled(768,768,Qt::KeepAspectRatio));
    return reader.read();
}
inline QImage picture(const QByteArray &block) {
    QDataStream stream(block);
    quint32 length=0,type=0;
    stream >> type;
    for(int i=0;i<2;++i) {
        stream >> length;
        if(length>quint32(block.size()) || stream.skipRawData(int(length))!=int(length)) return {};
    }
    stream.skipRawData(16);
    stream >> length;
    if (stream.status()!=QDataStream::Ok || length>quint32(stream.device()->bytesAvailable())) return {};
    return decode(stream.device()->read(length));
}
inline QImage ogg(QFile &f) {
    QByteArray packet;
    for(int page=0;page<160;++page) {
        const auto header=f.read(27);
        if(header.size()!=27 || !header.startsWith("OggS")) return {};
        const auto table=f.read(uchar(header.at(26)));
        for(uchar len:table) {
            packet+=f.read(len);
            if(len==255) continue;
            if(packet.startsWith("\003vorbis") || packet.startsWith("OpusTags")) {
                const QByteArray key="METADATA_BLOCK_PICTURE=";
                int at=packet.toUpper().indexOf(key);
                if(at<4) return {};
                const auto size=qFromLittleEndian<quint32>(reinterpret_cast<const uchar*>(packet.constData()+at-4));
                if(size<=quint32(key.size()) || size>quint32(packet.size()-at)) return {};
                return picture(QByteArray::fromBase64(packet.mid(at+key.size(),int(size)-key.size())));
            }
            packet.clear();
        }
    }
    return {};
}
inline QImage read(QString path) {
    QFile f(path);
    if(!f.open(QIODevice::ReadOnly)) return {};
    const auto magic=f.peek(10);
    if(magic.startsWith("OggS")) return ogg(f);
    if(magic.startsWith("fLaC")) {
        f.seek(4);
        while(f.pos()<12*1024*1024) {
            const auto header=f.read(4);
            if(header.size()!=4) break;
            const quint32 tag=qFromBigEndian<quint32>(reinterpret_cast<const uchar*>(header.constData()));
            int len=tag&0xffffff;
            if(((tag>>24)&127)==6 && len<=12*1024*1024) return picture(f.read(len));
            if(tag>>31 || !f.seek(f.pos()+len)) break;
        }
    }
    if(magic.startsWith("ID3") && magic.size()==10) {
        int length=0;
        for(int i=6;i<10;i++) length=(length<<7)|(magic[i]&127);
        f.seek(10);
        const auto tag=f.read(qMin(length,12*1024*1024));
        int pos=tag.indexOf("APIC");
        if(pos<0 && magic[3]==2) pos=tag.indexOf("PIC");
        if(pos<0) return {};
        int jpeg=tag.indexOf("\xff\xd8\xff",pos);
        int png=tag.indexOf("\x89PNG\r\n",pos);
        int start=jpeg<0 ? png : png<0 ? jpeg : qMin(jpeg,png);
        if(start>=0) return decode(tag.mid(start));
    }
    return {};
}
}
